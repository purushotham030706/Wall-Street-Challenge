package com.wsc.season;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Season fairness and clock-horizon rules:
 * - Rankings remain provisional while a season is ACTIVE.
 * - Final GLOBAL rankings lock only after season closes and require FINALIZED status.
 * - Late joiners must satisfy minimum trading-day participation to qualify for GLOBAL final rankings.
 * - CAREER simulations cannot advance past worldHorizonDate when configured.
 */
public final class SeasonProgressionService {

    private SeasonProgressionService() {
    }

    public static void ensureWithinWorldHorizon(String simulationKind, LocalDate targetSimDate, LocalDate worldHorizonDate) {
        Objects.requireNonNull(simulationKind, "simulationKind");
        Objects.requireNonNull(targetSimDate, "targetSimDate");
        if ("CAREER".equals(simulationKind) && worldHorizonDate != null && targetSimDate.isAfter(worldHorizonDate)) {
            throw new IllegalStateException(
                    "CAREER advancement blocked: target sim_date " + targetSimDate
                            + " exceeds shared world_horizon_date " + worldHorizonDate);
        }
    }

    public static boolean isRankingsLocked(String seasonStatus) {
        return "CLOSED".equals(seasonStatus);
    }

    public static boolean isEligibleForGlobalFinalRanking(
            String accountType,
            String participationStatus,
            LocalDate joinedSimDate,
            LocalDate seasonEndDate,
            int minTradingDaysRequired) {
        if (!"CAREER".equals(accountType)) {
            return false;
        }
        if (!"FINALIZED".equals(participationStatus)) {
            return false;
        }
        if (joinedSimDate == null || seasonEndDate == null) {
            return false;
        }
        long tradingDays = countTradingDaysInclusive(joinedSimDate, seasonEndDate);
        return tradingDays >= minTradingDaysRequired;
    }

    public static long countTradingDaysInclusive(LocalDate startInclusive, LocalDate endInclusive) {
        if (endInclusive.isBefore(startInclusive)) {
            return 0;
        }
        long count = 0;
        LocalDate d = startInclusive;
        while (!d.isAfter(endInclusive)) {
            DayOfWeek dow = d.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                count++;
            }
            d = d.plusDays(1);
        }
        return count;
    }
}
