package com.example.authenticatorapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TotpAccessibilityTextTest {
    @Test
    public void codeIsReadDigitByDigitPreservingLeadingZeros() {
        assertEquals("Authenticator code 0 1 2 3 4 5",
                TotpAccessibilityText.codeDescription("012345"));
        assertEquals("Authenticator code 0 0 0 0 0 0",
                TotpAccessibilityText.codeDescription("000000"));
    }

    @Test
    public void placeholderAndInvalidCodesHaveNoCodeToRead() {
        assertEquals("No authenticator code available",
                TotpAccessibilityText.codeDescription("------"));
        assertEquals("No authenticator code available",
                TotpAccessibilityText.codeDescription(null));
        assertEquals("No authenticator code available",
                TotpAccessibilityText.codeDescription(""));
    }

    @Test
    public void remainingTimeIsLabelledInSeconds() {
        assertEquals("Code refreshes in 30 seconds",
                TotpAccessibilityText.remainingDescription(30));
        assertEquals("Code refreshes in 1 second",
                TotpAccessibilityText.remainingDescription(1));
        assertEquals("Code is refreshing",
                TotpAccessibilityText.remainingDescription(0));
    }

    @Test
    public void newCodeIsAnnouncedOnlyWhenItChanges() {
        assertTrue(TotpAccessibilityText.shouldAnnounceNewCode("012345", "678901"));
        assertFalse(TotpAccessibilityText.shouldAnnounceNewCode("012345", "012345"));
        assertFalse(TotpAccessibilityText.shouldAnnounceNewCode(null, "012345"));
        assertFalse(TotpAccessibilityText.shouldAnnounceNewCode("012345", "------"));
    }
}
