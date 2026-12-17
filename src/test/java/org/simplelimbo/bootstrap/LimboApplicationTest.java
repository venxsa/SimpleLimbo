package org.simplelimbo.bootstrap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LimboApplicationTest {
    @Test
    void formatsSessionDurations() {
        assertEquals("0s", LimboApplication.formatDuration(0));
        assertEquals("51s", LimboApplication.formatDuration(51));
        assertEquals("2m 15s", LimboApplication.formatDuration(135));
        assertEquals("1h 1m 5s", LimboApplication.formatDuration(3665));
    }
}
