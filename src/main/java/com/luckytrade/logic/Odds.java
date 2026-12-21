package com.luckytrade.logic;

/** chance = ставка / приз * 0.90. Общая формула для сервера и клиента. */
public final class Odds {
    public static final double HOUSE_EDGE = 0.90;
    /** Ниже этого играть нельзя. Искусственный минимум шанса дал бы дюп: 1 булыжник за дорогой приз. */
    public static final double MIN_CHANCE = 0.005;
    public static final double MAX_CHANCE = 0.95;
    public static final double JACKPOT_CHANCE = 0.03;

    private Odds() {}

    public static double chance(double stakeValue, double prizeValue) {
        if (stakeValue <= 0 || prizeValue <= 0) return 0;
        double raw = stakeValue / prizeValue * HOUSE_EDGE;
        return raw < MIN_CHANCE ? 0 : Math.min(MAX_CHANCE, raw);
    }
}
