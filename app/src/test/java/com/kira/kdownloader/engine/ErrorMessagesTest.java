package com.kira.kdownloader.engine;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ErrorMessagesTest {
    @Test public void keepsOnlyTheReason() {
        String output = "WARNING: [youtube] Falling back to a generic downloader\n"
                + "         see the wiki for details\n"
                + "ERROR: [youtube] abc123: Video unavailable\n";
        assertEquals("abc123: Video unavailable", ErrorMessages.clean(output, "Failed"));
    }

    @Test public void dropsThePythonCause() {
        assertEquals("abc: Unable to download webpage: Connection refused", ErrorMessages.clean(
                "ERROR: [site] abc: Unable to download webpage: Connection refused"
                        + " (caused by TransportError('Connection refused'))", "Failed"));
    }

    @Test public void fallsBackWhenThereIsNoReason() {
        assertEquals("Failed", ErrorMessages.clean(null, "Failed"));
        assertEquals("Failed", ErrorMessages.clean("WARNING: something minor\n", "Failed"));
    }

    @Test public void leavesPlainMessagesAlone() {
        assertEquals("Connection refused", ErrorMessages.clean("Connection refused", "Failed"));
    }
}
