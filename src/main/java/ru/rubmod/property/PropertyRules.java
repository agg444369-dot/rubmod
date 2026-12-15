package ru.rubmod.property;

/** Общие константы для сервера и клиента (без серверных классов). */
public final class PropertyRules {
    private PropertyRules() {}

    /** Сколько процентов цены возвращается при продаже дома. */
    public static final int SELL_PERCENT = 80;

    // состояние дома для меню
    public static final int FREE = 0;
    public static final int MINE_OPEN = 1;
    public static final int MINE_LOCKED = 2;
    public static final int TAKEN = 3;

    // действия из меню
    public static final int BUY = 0;
    public static final int LOCK = 1;
    public static final int UNLOCK = 2;
    public static final int SELL = 3;
    public static final int DELETE = 4;
}
