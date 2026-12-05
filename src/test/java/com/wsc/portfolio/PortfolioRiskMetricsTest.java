package com.wsc.portfolio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortfolioRiskMetricsTest {

    @Test
    void returnsNullVolatilityAndSharpeWhenFewerThanTwoSnapshots() {
        PortfolioService.RiskMetrics rm = PortfolioService.computeRiskMetrics(
                new BigDecimal("1000000.00"),
                new BigDecimal("1005000.00"),
                List.of(new PortfolioService.SnapshotPoint(
                        LocalDate.of(2026, 12, 1),
                        new BigDecimal("1005000.00"),
                        new BigDecimal("900000.00"),
                        new BigDecimal("105000.00"))));

        assertEquals(new BigDecimal("0.50"), rm.cumulativeReturnPct());
        assertNull(rm.annualizedVolatilityPct());
        assertNull(rm.sharpeRatio());
        assertNotNull(rm.assumptionNote());
    }

    @Test
    void computesDrawdownVolatilityAndSharpeFromRealSnapshots() {
        List<PortfolioService.SnapshotPoint> snaps = List.of(
                new PortfolioService.SnapshotPoint(LocalDate.of(2026, 12, 1), new BigDecimal("1000000"), BigDecimal.ZERO, BigDecimal.ZERO),
                new PortfolioService.SnapshotPoint(LocalDate.of(2026, 12, 2), new BigDecimal("1020000"), BigDecimal.ZERO, BigDecimal.ZERO),
                new PortfolioService.SnapshotPoint(LocalDate.of(2026, 12, 3), new BigDecimal("990000"), BigDecimal.ZERO, BigDecimal.ZERO),
                new PortfolioService.SnapshotPoint(LocalDate.of(2026, 12, 4), new BigDecimal("1035000"), BigDecimal.ZERO, BigDecimal.ZERO)
        );
        PortfolioService.RiskMetrics rm = PortfolioService.computeRiskMetrics(
                new BigDecimal("1000000"), new BigDecimal("1035000"), snaps);

        assertEquals(new BigDecimal("3.50"), rm.cumulativeReturnPct());
        assertTrue(rm.maxDrawdownPct().compareTo(BigDecimal.ZERO) > 0);
        assertNotNull(rm.annualizedVolatilityPct());
        assertNotNull(rm.sharpeRatio());
    }
}
