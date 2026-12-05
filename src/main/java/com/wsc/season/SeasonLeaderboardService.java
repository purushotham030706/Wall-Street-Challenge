package com.wsc.season;

import com.wsc.common.tx.TransactionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Database-backed competitive seasons and dynamic leaderboard service.
 */
public class SeasonLeaderboardService {

    public record SeasonInfo(
            int seasonId,
            int seasonNo,
            String name,
            LocalDate startDate,
            LocalDate endDate,
            String status) {
    }

    public record LeaderboardEntry(
            int rank,
            String participantName,
            String participantType,
            String strategyOrRole,
            BigDecimal netWorth,
            BigDecimal returnPct,
            int tradeCount,
            String seasonName) {
    }

    private final TransactionManager txManager;

    public SeasonLeaderboardService(TransactionManager txManager) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
    }

    public Optional<SeasonInfo> findActiveSeason() throws SQLException {
        return txManager.inTransaction(this::findActiveSeasonInConnection);
    }

    private Optional<SeasonInfo> findActiveSeasonInConnection(Connection conn) throws SQLException {
        String sql = "SELECT id, season_no, name, start_date, end_date, status FROM season WHERE status = 'ACTIVE' ORDER BY season_no DESC LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                return Optional.empty();
            }
            return Optional.of(new SeasonInfo(
                    rs.getInt("id"),
                    rs.getInt("season_no"),
                    rs.getString("name"),
                    rs.getObject("start_date", LocalDate.class),
                    rs.getObject("end_date", LocalDate.class),
                    rs.getString("status")));
        }
    }

    public boolean joinActiveSeason(long userId) throws SQLException {
        return txManager.inTransaction(conn -> {
            Optional<SeasonInfo> maybeSeason = findActiveSeasonInConnection(conn);
            if (maybeSeason.isEmpty()) {
                return false;
            }
            SeasonInfo season = maybeSeason.get();
            String acctSql = """
                    SELECT ta.id, s.sim_date, c.starting_balance, w.available_balance
                    FROM simulation s
                    JOIN trading_account ta ON ta.simulation_id = s.id AND ta.user_id = s.user_id AND ta.account_type = 'CAREER'
                    JOIN career c ON c.trading_account_id = ta.id
                    JOIN wallet w ON w.trading_account_id = ta.id AND w.currency_code = ta.base_currency
                    WHERE s.user_id = ? AND s.kind = 'CAREER' AND s.status = 'ACTIVE'
                    """;
            long accountId;
            LocalDate simDate;
            BigDecimal startBal;
            BigDecimal availCash;
            try (PreparedStatement ps = conn.prepareStatement(acctSql)) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return false;
                    }
                    accountId = rs.getLong("id");
                    simDate = rs.getObject("sim_date", LocalDate.class);
                    startBal = rs.getBigDecimal("starting_balance");
                    availCash = rs.getBigDecimal("available_balance");
                }
            }

            String sql = """
                    INSERT IGNORE INTO season_participation
                      (season_id, trading_account_id, account_type, start_net_worth, current_net_worth, joined_sim_date, status)
                    VALUES (?, ?, 'CAREER', ?, ?, ?, 'ACTIVE')
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, season.seasonId());
                ps.setLong(2, accountId);
                ps.setBigDecimal(3, startBal);
                ps.setBigDecimal(4, availCash);
                ps.setObject(5, simDate);
                return ps.executeUpdate() > 0;
            }
        });
    }

    public List<LeaderboardEntry> listPublicLeaderboard(int limit) throws SQLException {
        return txManager.inTransaction(conn -> {
            Optional<SeasonInfo> maybeSeason = findActiveSeasonInConnection(conn);
            String seasonName = maybeSeason.map(SeasonInfo::name).orElse("Career Open League");

            String sql = """
                    SELECT COALESCE(u.username, ap.name) AS participant_name,
                           CASE WHEN ta.ai_persona_id IS NULL THEN 'PLAYER' ELSE 'AI_RIVAL' END AS participant_type,
                           COALESCE(ap.strategy_code, 'HUMAN') AS strategy_code,
                           COALESCE(c.starting_balance, ap.starting_capital, 1000000.0000) AS start_cap,
                           w.available_balance AS cash_bal,
                           COALESCE(SUM(
                               CASE WHEN h.quantity > 0 AND b.close_price IS NOT NULL THEN
                                   h.quantity * b.close_price * COALESCE(
                                       CASE WHEN i.currency_code = ta.base_currency THEN 1.0
                                            ELSE (SELECT r.rate FROM fx_rate r
                                                  WHERE r.base_currency = i.currency_code AND r.quote_currency = ta.base_currency
                                                    AND r.rate_date <= s.sim_date ORDER BY r.rate_date DESC LIMIT 1)
                                       END, 1.0)
                               ELSE 0 END
                           ), 0.0000) AS holdings_val,
                           (SELECT COUNT(*) FROM trade t WHERE t.trading_account_id = ta.id) AS trade_cnt
                    FROM trading_account ta
                    JOIN simulation s ON s.id = ta.simulation_id AND s.status = 'ACTIVE'
                    JOIN wallet w ON w.trading_account_id = ta.id AND w.currency_code = ta.base_currency
                    LEFT JOIN app_user u ON u.id = ta.user_id
                    LEFT JOIN career c ON c.trading_account_id = ta.id
                    LEFT JOIN ai_persona ap ON ap.id = ta.ai_persona_id
                    LEFT JOIN holding h ON h.trading_account_id = ta.id AND h.quantity > 0
                    LEFT JOIN instrument i ON i.id = h.instrument_id
                    LEFT JOIN price_path_bar b ON b.price_path_id = s.price_path_id AND b.instrument_id = h.instrument_id AND b.bar_date = s.sim_date
                    WHERE ta.status = 'ACTIVE'
                    GROUP BY ta.id, participant_name, participant_type, strategy_code, start_cap, cash_bal
                    """;

            List<LeaderboardEntry> raw = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal startCap = rs.getBigDecimal("start_cap");
                    BigDecimal cash = rs.getBigDecimal("cash_bal");
                    BigDecimal holdVal = rs.getBigDecimal("holdings_val");
                    BigDecimal netWorth = cash.add(holdVal).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal retPct = startCap.signum() > 0
                            ? netWorth.subtract(startCap).multiply(BigDecimal.valueOf(100))
                                    .divide(startCap, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    raw.add(new LeaderboardEntry(
                            0,
                            rs.getString("participant_name"),
                            rs.getString("participant_type"),
                            rs.getString("strategy_code"),
                            netWorth,
                            retPct,
                            rs.getInt("trade_cnt"),
                            seasonName));
                }
            }

            raw.sort(Comparator.comparing(LeaderboardEntry::returnPct).reversed()
                    .thenComparing(LeaderboardEntry::netWorth, Comparator.reverseOrder()));

            List<LeaderboardEntry> ranked = new ArrayList<>();
            int max = Math.min(limit, raw.size());
            for (int i = 0; i < max; i++) {
                LeaderboardEntry e = raw.get(i);
                ranked.add(new LeaderboardEntry(
                        i + 1, e.participantName(), e.participantType(), e.strategyOrRole(),
                        e.netWorth(), e.returnPct(), e.tradeCount(), e.seasonName()));
            }
            return ranked;
        });
    }
}
