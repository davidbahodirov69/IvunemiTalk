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
        "кг → фунты", "фунты → кг", "°C → °F", "°F → °C", "UTC → местное время",
        "Градусы → радианы", "Радианы → градусы", "Метры → футы", "Футы → метры",
        "Литры → галлоны США", "Галлоны США → литры", "UTC → часовой пояс", "Валюта по своему курсу"};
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
        if (option == 16) {
            String[] parts=s.split(" +");
            if(parts.length!=4 || !parts[0].matches("[+-]?[0-9]{1,16}([.,][0-9]{1,8})?")
                    || !parts[2].matches("[0-9]{1,16}([.,][0-9]{1,12})?")
                    || !parts[1].matches("[A-Za-z]{3}") || !parts[3].matches("[A-Za-z]{3}")) throw new IllegalArgumentException();
            java.util.Currency from=java.util.Currency.getInstance(parts[1].toUpperCase(Locale.US));
            java.util.Currency to=java.util.Currency.getInstance(parts[3].toUpperCase(Locale.US));
            BigDecimal rate=new BigDecimal(parts[2].replace(',','.'));
            if(rate.signum()<=0 || from.equals(to) || to.getDefaultFractionDigits()<0)throw new IllegalArgumentException();
            return new BigDecimal(parts[0].replace(',','.')).multiply(rate)
                .setScale(to.getDefaultFractionDigits(),java.math.RoundingMode.HALF_EVEN)
                .toPlainString().replace('.',',')+" "+to.getCurrencyCode();
        }
        if (option == 8 || option == 15) {
            TimeZone target=TimeZone.getDefault();
            if(option==15){
                int space=s.lastIndexOf(' ');
                if(space!=16)throw new IllegalArgumentException();
                String zone=s.substring(space+1);
                if(!java.util.Arrays.asList(TimeZone.getAvailableIDs()).contains(zone))throw new IllegalArgumentException();
                target=TimeZone.getTimeZone(zone);
                s=s.substring(0,space);
            }
            if (!s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}")) throw new IllegalArgumentException();
            SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
            utc.setLenient(false);
            utc.setTimeZone(TimeZone.getTimeZone("UTC"));
            try {
                SimpleDateFormat output=new SimpleDateFormat("yyyy-MM-dd HH:mm Z",Locale.US);
                output.setTimeZone(target);
                return output.format(utc.parse(s));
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
            case 9: v=v.multiply(BigDecimal.valueOf(Math.PI)).divide(BigDecimal.valueOf(180),MC); suffix=" рад"; break;
            case 10: v=v.multiply(BigDecimal.valueOf(180)).divide(BigDecimal.valueOf(Math.PI),MC); suffix="°"; break;
            case 11: v=v.divide(new BigDecimal("0.3048"),MC); suffix=" ft"; break;
            case 12: v=v.multiply(new BigDecimal("0.3048"),MC); suffix=" м"; break;
            case 13: v=v.divide(new BigDecimal("3.785411784"),MC); suffix=" gal US"; break;
            case 14: v=v.multiply(new BigDecimal("3.785411784"),MC); suffix=" л"; break;
            default: throw new IllegalArgumentException();
        }
        return v.stripTrailingZeros().toPlainString().replace('.', ',') + suffix;
    }
}
