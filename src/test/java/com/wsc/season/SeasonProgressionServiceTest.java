package com.wsc.season;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonProgressionServiceTest {

    @Test
    void blocksCareerClockAdvancementBeyondWorldHorizon() {
        LocalDate horizon = LocalDate.of(2026, 3, 31);
        SeasonProgressionService.ensureWithinWorldHorizon("CAREER", LocalDate.of(2026, 3, 31), horizon);
        assertThrows(IllegalStateException.class, () ->
                SeasonProgressionService.ensureWithinWorldHorizon("CAREER", LocalDate.of(2026, 4, 1), horizon));
        // Practice runs on a private price path and is not bound by world horizon
        SeasonProgressionService.ensureWithinWorldHorizon("PRACTICE", LocalDate.of(2026, 5, 1), horizon);
    }

    @Test
    void globalRankingRequiresCareerAccountFinalizedAndMinimumDays() {
        LocalDate end = LocalDate.of(2026, 3, 31);
        assertTrue(SeasonProgressionService.isEligibleForGlobalFinalRanking(
                "CAREER", "FINALIZED", LocalDate.of(2026, 3, 1), end, 10));
        assertFalse(SeasonProgressionService.isEligibleForGlobalFinalRanking(
                "CAREER", "ACTIVE", LocalDate.of(2026, 3, 1), end, 10));
        assertFalse(SeasonProgressionService.isEligibleForGlobalFinalRanking(
                "AI", "FINALIZED", LocalDate.of(2026, 3, 1), end, 10));
        assertFalse(SeasonProgressionService.isEligibleForGlobalFinalRanking(
                "CAREER", "FINALIZED", LocalDate.of(2026, 3, 25), end, 10));
    }
}
