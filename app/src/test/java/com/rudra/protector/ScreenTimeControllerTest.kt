package com.rudra.protector

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeControllerTest {
    @Test fun doesNotReachLimitBeforeThreshold() {
        assertFalse(ScreenTimeController.hasReachedLimit(59 * 60_000L, 60))
    }

    @Test fun reachesLimitAtExactThreshold() {
        assertTrue(ScreenTimeController.hasReachedLimit(60 * 60_000L, 60))
    }

    @Test fun reachesLimitAfterThreshold() {
        assertTrue(ScreenTimeController.hasReachedLimit(61 * 60_000L, 60))
    }

    @Test fun zeroOrNegativeLimitNeverBlocks() {
        assertFalse(ScreenTimeController.hasReachedLimit(5 * 60_000L, 0))
        assertFalse(ScreenTimeController.hasReachedLimit(5 * 60_000L, -1))
    }
}
