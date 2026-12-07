package com.moakiee.pigmeecraft.integration.create;

/** Speeds are relative to one hand crank; honey-glazed carrots give 16 SU/RPM, golden carrots and a lure give 32 SU/RPM. */
public enum WheelBoost {
    NONE(1, 0), CARROT(2, 5 * 60 * 20), HONEY_GLAZED_CARROT(3, 10 * 60 * 20),
    GOLDEN_CARROT(4, 10 * 60 * 20), LURED(4, 30 * 60 * 20), STRIKE(0, 10 * 60 * 20);

    public final int speedMultiplier;
    public final int durationTicks;

    WheelBoost(int speedMultiplier, int durationTicks) {
        this.speedMultiplier = speedMultiplier;
        this.durationTicks = durationTicks;
    }

    public float capacityPerRpm(float handCrankCapacity) {
        return switch (this) {
            case HONEY_GLAZED_CARROT -> 16;
            case GOLDEN_CARROT, LURED -> 32;
            case STRIKE -> 0;
            default -> handCrankCapacity;
        };
    }

    public boolean accepts(WheelBoost meal) {
        return this != LURED && this != STRIKE
                && (meal == CARROT || meal == HONEY_GLAZED_CARROT || meal == GOLDEN_CARROT)
                && meal.ordinal() >= ordinal();
    }

    public static WheelBoost read(String name) {
        try { return valueOf(name); }
        catch (IllegalArgumentException exception) { return NONE; }
    }
}
