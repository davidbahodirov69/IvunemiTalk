package org.telegram.ui;

import java.util.TimeZone;

public final class CalculatorCheck {
    static void check(String source, int action, String expected) {
        String actual = DGramCalculator.convert(source, action);
        if (!expected.equals(actual)) throw new AssertionError(source + " → " + actual);
    }
    static void reject(String source, int action) {
        try {
            DGramCalculator.convert(source, action);
            throw new AssertionError(source);
        } catch (IllegalArgumentException | ArithmeticException expected) {
            // Invalid drafts must not produce a replacement.
        }
    }
    public static void main(String[] args) {
        check("2 + 3 × 4", 0, "14");
        check("-(1,2 + 2.8) ÷ 2", 0, "-2");
        check("1234567.5", 1, "1\u202f234\u202f567,5");
        check("1.609344", 2, "1 mi");
        check("2", 3, "3,218688 км");
        check("0.45359237", 4, "1 lb");
        check("1", 5, "0,45359237 кг");
        check("0", 6, "32 °F");
        check("212", 7, "100 °C");
        TimeZone previous = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+05:00"));
            check("2024-02-29 23:30", 8, "2024-03-01 04:30 +0500");
            reject("2025-02-29 23:30", 8);
        } finally {
            TimeZone.setDefault(previous);
        }
        for (String bad : new String[]{"", "1/0", "1+2)", "1e8", "(1", "1,,2", "-----------------1", "8()", "1 2"}) reject(bad, 0);
    }
}
