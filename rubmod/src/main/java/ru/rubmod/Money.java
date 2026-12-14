package ru.rubmod;

/** Форматирование сумм: 12 500 ₽ */
public final class Money {
    private Money() {}

    public static String fmt(long value) {
        String digits = Long.toString(Math.abs(value));
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (int i = digits.length() - 1; i >= 0; i--) {
            sb.append(digits.charAt(i));
            if (++count % 3 == 0 && i > 0) sb.append(' ');
        }
        sb.reverse();
        return (value < 0 ? "-" : "") + sb + " \u20bd";
    }
}
