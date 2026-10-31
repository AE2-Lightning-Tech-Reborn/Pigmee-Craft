package com.moakiee.pigmeecraft.integration.create;

/** Speeds are relative to one hand crank; golden carrots provide a fixed 32 SU/RPM. */
public enum WheelBoost {
    NONE(1, 0), CARROT(2, 5 * 60 * 20), GOLDEN_CARROT(4, 10 * 60 * 20);

    public final int speedMultiplier;
    public final int durationTicks;

    WheelBoost(int speedMultiplier, int durationTicks) {
        this.speedMultiplier = speedMultiplier;
        this.durationTicks = durationTicks;
    }

    public float capacityPerRpm(float handCrankCapacity) {
        return this == GOLDEN_CARROT ? 32 : handCrankCapacity;
    }

    public boolean accepts(WheelBoost meal) {
        return meal != NONE && meal.ordinal() >= ordinal();
    }

    public static WheelBoost read(String name) {
        try { return valueOf(name); }
        catch (IllegalArgumentException exception) { return NONE; }
    }
}
