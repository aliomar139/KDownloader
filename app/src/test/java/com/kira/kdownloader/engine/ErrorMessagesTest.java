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

    @Test public void dropsTheBugReportRequest() {
        assertEquals("abc: Unable to extract title", ErrorMessages.clean(
                "ERROR: [site] abc: Unable to extract title; please report this issue on  https://example.com ,"
                        + " filling out the template. Confirm you are on the latest version", "Failed"));
    }

    @Test public void explainsCommonReasonsInPlainWords() {
        assertEquals("The connection to this site is not secure, so it was stopped. "
                + "Check the address, or try another network.", ErrorMessages.explain(
                "ERROR: [generic] video: Unable to download webpage: [SSL: CERTIFICATE_VERIFY_FAILED]", "Failed"));
        assertEquals("Could not find this site. Check the address and your internet connection.",
                ErrorMessages.explain("ERROR: Failed to resolve 'nosuch.example'", "Failed"));
        assertEquals("Could not connect to this site. Check your internet connection and try again.",
                ErrorMessages.explain("ERROR: [site] a: The read operation timed out", "Failed"));
        assertEquals("No video or audio was found at this link, or the site is not supported.",
                ErrorMessages.explain("ERROR: Unsupported URL: https://example.com/", "Failed"));
    }

    @Test public void explainKeepsOtherReasons() {
        assertEquals("abc: Video unavailable",
                ErrorMessages.explain("ERROR: [youtube] abc: Video unavailable", "Failed"));
        assertEquals("Failed", ErrorMessages.explain(null, "Failed"));
    }

    @Test public void fallsBackWhenThereIsNoReason() {
        assertEquals("Failed", ErrorMessages.clean(null, "Failed"));
        assertEquals("Failed", ErrorMessages.clean("WARNING: something minor\n", "Failed"));
    }

    @Test public void leavesPlainMessagesAlone() {
        assertEquals("Connection refused", ErrorMessages.clean("Connection refused", "Failed"));
    }
}
