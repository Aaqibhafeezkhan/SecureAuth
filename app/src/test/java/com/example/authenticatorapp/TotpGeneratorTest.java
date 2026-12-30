package com.example.authenticatorapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class TotpGeneratorTest {
    private static final String RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    public void generatesExistingRfc6238Example() throws Exception {
        assertEquals("287082", TotpGenerator.generate(RFC_SECRET, 59_000L));
    }

    @Test
    public void generatesRfc4226AppendixDVectors() throws Exception {
        String[] expected = {
                "755224", "287082", "359152", "969429", "338314",
                "254676", "287922", "162583", "399871", "520489"
        };
        for (int counter = 0; counter < expected.length; counter++) {
            assertEquals(expected[counter], TotpGenerator.generate(RFC_SECRET, counter * 30_000L));
        }
    }

    @Test
    public void generatesRfc6238Sha1Vectors() throws Exception {
        long[] timestamps = {
                1_111_111_109_000L,
                1_111_111_111_000L,
                1_234_567_890_000L,
                2_000_000_000_000L,
                20_000_000_000_000L
        };
        String[] expected = {"081804", "050471", "005924", "279037", "353130"};
        for (int index = 0; index < timestamps.length; index++) {
            assertEquals(expected[index], TotpGenerator.generate(RFC_SECRET, timestamps[index]));
        }
    }

    @Test
    public void generatesEightDigitRfc6238Sha1KnownAnswer() throws Exception {
        assertEquals("94287082", TotpGenerator.generate(RFC_SECRET, 59_000L, 8, 30L));
    }

    @Test
    public void supportsAlternatePeriodsWithoutChangingTheDefaultOverload() throws Exception {
        assertEquals(TotpGenerator.generate(RFC_SECRET, 0L),
                TotpGenerator.generate(RFC_SECRET, 59_000L, 6, 60L));
        assertEquals(TotpGenerator.generate(RFC_SECRET, 45_000L),
                TotpGenerator.generate(RFC_SECRET, 59_000L, 6, 15L));
        assertEquals(TotpGenerator.generate(RFC_SECRET, 59_000L),
                TotpGenerator.generate(RFC_SECRET, 59_000L, 6, 30L));
    }

    @Test
    public void rejectsUnsupportedCodeLengthsAndPeriods() throws Exception {
        for (int digits : new int[] {5, 7, 9}) {
            try {
                TotpGenerator.generate(RFC_SECRET, 59_000L, digits, 30L);
                fail("expected unsupported code length to be rejected");
            } catch (IllegalArgumentException expected) {
                assertTrue(expected.getMessage().contains("6 or 8"));
            }
        }
        for (long period : new long[] {0L, 10L, 45L, 120L}) {
            try {
                TotpGenerator.generate(RFC_SECRET, 59_000L, 6, period);
                fail("expected unsupported period to be rejected");
            } catch (IllegalArgumentException expected) {
                assertTrue(expected.getMessage().contains("15, 30, or 60"));
            }
        }
    }

    @Test
    public void codeRemainsStableWithinThirtySecondWindow() throws Exception {
        assertEquals(TotpGenerator.generate(RFC_SECRET, 0L),
                TotpGenerator.generate(RFC_SECRET, 29_999L));
        assertEquals(TotpGenerator.generate(RFC_SECRET, 30_000L),
                TotpGenerator.generate(RFC_SECRET, 59_999L));
    }

    @Test
    public void normalizesBase32CaseWhitespaceHyphensAndPadding() throws Exception {
        String canonical = TotpGenerator.generate("JBSWY3DPEHPK3PXP", 59_000L);
        assertEquals(canonical, TotpGenerator.generate("jbswy3dpehpk3pxp", 59_000L));
        assertEquals(canonical, TotpGenerator.generate("JBSW Y3DP EHPK 3PXP", 59_000L));
        assertEquals(canonical, TotpGenerator.generate("JBSW-Y3DP-EHPK-3PXP", 59_000L));
        String padded = TotpGenerator.generate("GAYTEMZUGU3DOOBZGA======", 59_000L);
        assertEquals(padded, TotpGenerator.generate("gayt emzu gu3d oobz ga=== ===", 59_000L));
        assertEquals(padded, TotpGenerator.generate("GAYT-EMZU-GU3D-OOBZ-GA======", 59_000L));
    }

    @Test
    public void acceptsValidPaddedAndUnpaddedSecretsFromEveryPaddingGroup() throws Exception {
        String[][] pairs = {
                {"MY======", "MY"},
                {"MZXQ====", "MZXQ"},
                {"MZXW6===", "MZXW6"},
                {"MZXW6YQ=", "MZXW6YQ"},
                {"MZXW6YTB", "MZXW6YTB"},
                {"GAYTEMZUGU3DOOBZGA======", "GAYTEMZUGU3DOOBZGA"},
                {"GAYTEMZUGU3DOOBZGAYQ====", "GAYTEMZUGU3DOOBZGAYQ"},
                {"GAYTEMZUGU3DOOBZGAYTE===", "GAYTEMZUGU3DOOBZGAYTE"},
                {"GAYTEMZUGU3DOOBZGAYTEMY=", "GAYTEMZUGU3DOOBZGAYTEMY"}
        };
        for (String[] pair : pairs) {
            assertEquals(pair[0] + " matches its unpadded form",
                    TotpGenerator.generate(pair[1], 59_000L),
                    TotpGenerator.generate(pair[0], 59_000L));
        }
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGA======"));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGA"));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYQ===="));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYQ"));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTE==="));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTE"));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTEMY="));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTEMY"));
    }

    @Test
    public void rejectsEmbeddedPaddingAndInvalidPaddingCounts() throws Exception {
        String[] invalid = {
                "MZXW6===A",
                "MZX=W6===",
                "MZXW6= ==A",
                "MZXW6=",
                "MZXW6====",
                "MZXW6======",
                "GAYTEMZUGU3DOOBZGA=====",
                "GAYTEMZUGU3DOOBZGA=======",
                "JBSWY3DPEHPK3PXP====",
                "========",
                "====",
                "="
        };
        for (String secret : invalid) {
            assertFalse(secret, TotpGenerator.isValidSecret(secret));
            assertGenerateRejected(secret);
        }
    }

    @Test
    public void rejectsIllegalBase32EncodedLengths() {
        // Unpadded lengths with a remainder of 1, 3, or 6 cannot encode bytes.
        String[] invalid = {
                "GEZDGNBVGY3TQOJQG",
                "GEZDGNBVGY3TQOJQGEZ",
                "GEZDGNBVGY3TQOJQGEZDGZ",
                "GAYTEMZUGU3DOOBZG",
                "GAYTEMZUGU3DOOBZGAY"
        };
        for (String secret : invalid) {
            int remainder = secret.length() % 8;
            assertTrue("fixture must have an illegal length: " + secret,
                    remainder == 1 || remainder == 3 || remainder == 6);
            assertFalse(secret, TotpGenerator.isValidSecret(secret));
        }
        // Padded forms of the 11, 13, and 14 byte secrets stay valid.
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGA======"));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTE==="));
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTEMY="));
    }

    @Test
    public void rejectsNonZeroBase32TrailingBits() {
        // MZXW6 ends a 3-byte value with one leftover bit; 7 sets it to 1.
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGA"));
        assertFalse(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGB"));
        // A 12-byte value ends with four leftover bits; Q has them all zero.
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYQ"));
        assertFalse(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYR"));
        // A 13-byte value ends with one leftover bit; E (00100) has it zero,
        // F (00101) sets it.
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTE"));
        assertFalse(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTF"));
        // A 14-byte value ends with three leftover bits; Y (11000) has them zero,
        // Z (11001) sets the lowest one.
        assertTrue(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTEMY"));
        assertFalse(TotpGenerator.isValidSecret("GAYTEMZUGU3DOOBZGAYTEMZ"));
        try {
            TotpGenerator.generate("GAYTEMZUGU3DOOBZGAYTEMZ", 59_000L);
            fail("expected non-zero trailing bits to be rejected");
        } catch (Exception exception) {
            assertTrue(exception instanceof IllegalArgumentException);
            assertTrue(exception.getMessage().contains("trailing bits"));
        }
    }

    @Test
    public void rejectsEmptyBlankNullAndInvalidBase32Characters() {
        assertFalse(TotpGenerator.isValidSecret(""));
        assertFalse(TotpGenerator.isValidSecret("   "));
        assertFalse(TotpGenerator.isValidSecret(null));
        assertFalse(TotpGenerator.isValidSecret("JBSWY3DPEHPK3PX0"));
        assertFalse(TotpGenerator.isValidSecret("JBSWY3DPEHPK3PX1"));
        assertFalse(TotpGenerator.isValidSecret("JBSWY3DPEHPK3PX8"));
        assertFalse(TotpGenerator.isValidSecret("JBSWY3DPEHPK3PX9"));
        assertFalse(TotpGenerator.isValidSecret("JBSWY3DPEHPK3PX="));
        assertFalse(TotpGenerator.isValidSecret("JBSW Y3DP EHPK 3PX\u00e9"));
    }

    @Test
    public void enforcesMinimumDecodedSecretLength() {
        assertFalse(TotpGenerator.isValidSecret("GEZDGNBVGY3TQOJ"));
        assertTrue(TotpGenerator.isValidSecret("GEZDGNBVGY3TQOJQ"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void generateRejectsNullSecret() throws Exception {
        TotpGenerator.generate(null, 0L);
    }

    private static void assertGenerateRejected(String secret) throws Exception {
        try {
            TotpGenerator.generate(secret, 59_000L);
            fail("expected malformed Base32 to be rejected: " + secret);
        } catch (Exception exception) {
            assertTrue(exception instanceof IllegalArgumentException);
        }
    }
}
