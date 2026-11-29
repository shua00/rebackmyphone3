package com.example.devicefinder;

import static org.junit.Assert.*;
import org.junit.Test;

public class FileLoggerTest {
    @Test public void fileLogRecordsUseRealLineBreaksAndEscapeEmbeddedEventBreaks() {
        String first = FileLogger.encodeLineRecord("first event");
        String second = FileLogger.encodeLineRecord("second\ncontinued");
        String combined = first + second;

        assertEquals("first event\n", first);
        assertEquals("second\\ncontinued\n", second);
        assertEquals(2, combined.split("\n", -1).length - 1);
        assertTrue(combined.endsWith("\n"));
    }
}
