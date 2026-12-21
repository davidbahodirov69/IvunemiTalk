package org.telegram.ui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

/** Explicit, offline operations on a short plain-text draft. */
final class DGramCalculator {
    static final String[] OPTIONS = {"Вычислить", "Разделить разряды", "км → мили", "мили → км",
        "кг → фунты", "фунты → кг", "°C → °F", "°F → °C", "UTC → местное время"};
    private static final MathContext MC = MathContext.DECIMAL128;
    private final String input;
    private int pos;
    private DGramCalculator(String source) {
        input = source.replace(',', '.').replace('×','*').replace('÷','/').replace('−','-');
    }

    private boolean take(char c) {
        while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) pos++;
        if (pos == input.length() || input.charAt(pos) != c) return false;
        pos++;
        return true;
    }

    private BigDecimal atom(int depth) {
        if (depth > 16) throw new IllegalArgumentException();
        if (take('-')) return atom(depth + 1).negate();
        if (take('+')) return atom(depth + 1);
        if (take('(')) {
            BigDecimal value = sum(depth + 1);
            if (!take(')')) throw new IllegalArgumentException();
            return value;
        }
        int start = pos;
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (c != '.' && (c < '0' || c > '9')) break;
            pos++;
        }
        if (pos - start > 34) throw new IllegalArgumentException();
        return new BigDecimal(input.substring(start, pos));
    }

    private BigDecimal product(int depth) {
        BigDecimal v = atom(depth);
        while (true) {
            if (take('*')) v = v.multiply(atom(depth), MC);
            else if (take('/')) v = v.divide(atom(depth), MC);
            else return v;
        }
    }

    private BigDecimal sum(int depth) {
        BigDecimal v = product(depth);
        while (true) {
            if (take('+')) v = v.add(product(depth), MC);
            else if (take('-')) v = v.subtract(product(depth), MC);
            else return v;
        }
    }

    static String convert(String draft, int option) {
        if (draft.length() > 160) throw new IllegalArgumentException();
        String s = draft.trim();
        if (option == 8) {
            if (!s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}")) throw new IllegalArgumentException();
            SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
            utc.setLenient(false);
            utc.setTimeZone(TimeZone.getTimeZone("UTC"));
            try {
                return new SimpleDateFormat("yyyy-MM-dd HH:mm Z", Locale.US).format(utc.parse(s));
            } catch (java.text.ParseException invalid) {
                throw new IllegalArgumentException(invalid);
            }
        }
        DGramCalculator parser = new DGramCalculator(s);
        BigDecimal v = parser.sum(0);
        if (parser.pos != s.length()) throw new IllegalArgumentException();
        BigDecimal mile = new BigDecimal("1.609344"), pound = new BigDecimal("0.45359237");
        BigDecimal ratio = new BigDecimal("1.8"), offset = BigDecimal.valueOf(32);
        String suffix = "";
        switch (option) {
            case 0: break;
            case 1:
                DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
                symbols.setGroupingSeparator('\u202f');
                symbols.setDecimalSeparator(',');
                DecimalFormat grouped = new DecimalFormat("#,##0", symbols);
                grouped.setMaximumFractionDigits(Math.max(0, v.scale()));
                return grouped.format(v);
            case 2: v = v.divide(mile, MC); suffix = " mi"; break;
            case 3: v = v.multiply(mile, MC); suffix = " км"; break;
            case 4: v = v.divide(pound, MC); suffix = " lb"; break;
            case 5: v = v.multiply(pound, MC); suffix = " кг"; break;
            case 6: v = v.multiply(ratio, MC).add(offset); suffix = " °F"; break;
            case 7: v = v.subtract(offset).divide(ratio, MC); suffix = " °C"; break;
            default: throw new IllegalArgumentException();
        }
        return v.stripTrailingZeros().toPlainString().replace('.', ',') + suffix;
    }
}
