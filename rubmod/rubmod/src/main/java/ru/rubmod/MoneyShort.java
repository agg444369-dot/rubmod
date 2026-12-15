package ru.rubmod;

/** Короткая запись сумм для карты: 12,5 тыс ₽, 1,2 млн ₽, 3 млрд ₽ ... */
public final class MoneyShort {
    private static final String[] UNITS = {"тыс", "млн", "млрд", "трлн", "квдрлн", "квнтлн"};
    private static final long[] DIVS = {
            1_000L, 1_000_000L, 1_000_000_000L, 1_000_000_000_000L,
            1_000_000_000_000_000L, 1_000_000_000_000_000_000L
    };

    private MoneyShort() {}

    public static String fmt(long v) {
        if (v < 0) return "-" + fmt(-v);
        if (v < 10_000) return group(v) + " ₽";

        int idx = 0;
        for (int k = 0; k < DIVS.length; k++) {
            if (v >= DIVS[k]) idx = k;
        }
        double r = Math.round((double) v / DIVS[idx] * 10) / 10.0;
        // 999,96 тыс округляется до 1000 -> переходим в следующую единицу
        if (r >= 1000 && idx < DIVS.length - 1) {
            idx++;
            r = Math.round((double) v / DIVS[idx] * 10) / 10.0;
        }
        String num = (r == Math.floor(r)) ? String.valueOf((long) r) : String.valueOf(r).replace('.', ',');
        return num + " " + UNITS[idx] + " ₽";
    }

    /** 3000 -> "3 000" */
    private static String group(long v) {
        String s = String.valueOf(v);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && (s.length() - i) % 3 == 0) sb.append(' ');
            sb.append(s.charAt(i));
        }
        return sb.toString();
    }
}
