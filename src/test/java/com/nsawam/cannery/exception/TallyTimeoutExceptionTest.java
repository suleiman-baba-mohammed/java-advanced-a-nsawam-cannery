package com.nsawam.cannery.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class TallyTimeoutExceptionTest {

    @Test
    void describesTheLimitInSecondsAndHowManyLogsWereUnfinished() {
        TallyTimeoutException error = new TallyTimeoutException(Duration.ofMinutes(1), 3, 150);

        assertEquals("counting did not finish within 60 s; 3 of 150 logs were still being counted",
                error.getMessage());
    }

    @Test
    void describesALimitUnderASecondInMilliseconds() {
        TallyTimeoutException error = new TallyTimeoutException(Duration.ofMillis(200), 1, 2);

        assertEquals("counting did not finish within 200 ms; 1 of 2 logs were still being counted",
                error.getMessage());
    }

    @Test
    void namesAMissingTimeLimit() {
        NullPointerException error = assertThrows(NullPointerException.class,
                () -> new TallyTimeoutException(null, 1, 2));

        assertEquals("timeLimit", error.getMessage());
    }
}
