package com.moakiee.pigmeecraft.logic.bank;

import java.math.BigInteger;

/** Quantity-independent account curve. Deposits blend rates; withdrawals preserve the curve. */
public final class PigmeeBankLedger {
    public static final long DEFAULT_TIME_SCALE_TICKS = 5L * 24_000;
    public static final BigInteger UNIT = BigInteger.TEN.pow(12);
    private static final BigInteger DISPLAY_RATE_SCALE = BigInteger.valueOf(1_000_000_000);
    private static final BigInteger HUNDRED = BigInteger.valueOf(100);
    private static final BigInteger NINETY_FIVE = BigInteger.valueOf(95);
    public static final long INITIAL_RATE = 500_000_000;
    public static final long LIMIT_RATE = 950_000_000;
    private final BigInteger capacityUnits;
    private BigInteger principalUnits = BigInteger.ZERO;
    private Ratio anchorRate = new Ratio(BigInteger.ONE, BigInteger.TWO);
    private long anchorTime;
    private long timeScaleTicks = DEFAULT_TIME_SCALE_TICKS;

    public PigmeeBankLedger() { capacityUnits = null; }
    public PigmeeBankLedger(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Invalid capacity");
        capacityUnits = UNIT.multiply(BigInteger.valueOf(capacity));
    }

    public record Snapshot(BigInteger principalUnits, BigInteger rateNumerator, BigInteger rateDenominator,
            long anchorTime, long timeScaleTicks) {}
    private record Ratio(BigInteger numerator, BigInteger denominator) {}

    public BigInteger principalUnits() { return principalUnits; }
    public boolean isEmpty() { return principalUnits.signum() == 0; }
    public int roomUpTo(int amount) {
        if (amount <= 0) return 0;
        if (capacityUnits == null) return amount;
        return capacityUnits.subtract(principalUnits).max(BigInteger.ZERO).divide(UNIT)
                .min(BigInteger.valueOf(amount)).intValue();
    }
    public boolean deposit(int amount, long now, long timeScale) {
        return deposit((long) amount, now, timeScale);
    }

    /** A bulk deposit is one transaction even at the ME long limit. */
    public boolean deposit(long amount, long now, long timeScale) {
        if (amount <= 0 || capacityUnits != null && amount > roomUpTo(Integer.MAX_VALUE)) return false;
        addAtRate(UNIT.multiply(BigInteger.valueOf(amount)), INITIAL_RATE, now, timeScale);
        return true;
    }

    /** Exchange complete groups at face value. Leave fractional principal and its rate untouched. */
    public BigInteger exchangePrincipal(long groupSize) {
        if (groupSize <= 0) throw new IllegalArgumentException("Invalid exchange size");
        var result = principalUnits.divideAndRemainder(UNIT.multiply(BigInteger.valueOf(groupSize)));
        principalUnits = result[1];
        return result[0];
    }

    /** Importing old independently aged deposits also uses their existing rate here. */
    public void addAtRate(BigInteger units, long rate, long now, long timeScale) {
        if (units.signum() <= 0 || now < 0 || timeScale < 1 || timeScale > Integer.MAX_VALUE
                || rate < INITIAL_RATE || rate >= LIMIT_RATE
                || capacityUnits != null && principalUnits.add(units).compareTo(capacityUnits) > 0) {
            throw new IllegalArgumentException("Invalid deposit");
        }
        Ratio current = ratio(now);
        BigInteger total = principalUnits.add(units);
        BigInteger numerator = principalUnits.multiply(current.numerator).multiply(DISPLAY_RATE_SCALE)
                .add(units.multiply(BigInteger.valueOf(rate)).multiply(current.denominator));
        BigInteger denominator = total.multiply(current.denominator).multiply(DISPLAY_RATE_SCALE);
        // Precision scales with the balance: blending loses < one 10^-12-item/mB quantum,
        // even when a tiny deposit is added to an account far larger than Long.MAX_VALUE.
        // A decimal denominator also prevents denominator size growing with transaction history.
        BigInteger scale = BigInteger.TEN.pow(Math.max(12, total.toString().length()));
        anchorRate = new Ratio(numerator.multiply(scale).divide(denominator), scale);
        if (isEmpty()) timeScaleTicks = timeScale;
        principalUnits = total;
        anchorTime = now;
    }

    private Ratio ratio(long now) { return evolve(anchorRate, anchorTime, timeScaleTicks, now); }
    private static Ratio evolve(Ratio initial, long start, long timeScale, long now) {
        long elapsed = now <= start ? 0 : now - start;
        if (elapsed == 0) return initial;
        // gap = .95-r. Evolve gap/(1+gap*t/(.45*T)) using exact integer fractions.
        BigInteger gapNumerator = NINETY_FIVE.multiply(initial.denominator)
                .subtract(HUNDRED.multiply(initial.numerator));
        BigInteger gapDenominator = HUNDRED.multiply(initial.denominator);
        BigInteger base = BigInteger.valueOf(45).multiply(BigInteger.valueOf(timeScale));
        BigInteger gapTop = gapNumerator.multiply(base);
        BigInteger gapBottom = gapDenominator.multiply(base)
                .add(HUNDRED.multiply(BigInteger.valueOf(elapsed)).multiply(gapNumerator));
        return new Ratio(NINETY_FIVE.multiply(gapBottom).subtract(HUNDRED.multiply(gapTop)),
                HUNDRED.multiply(gapBottom));
    }
    public long rate(long now) {
        Ratio rate = ratio(now);
        return rate.numerator.multiply(DISPLAY_RATE_SCALE).divide(rate.denominator).longValueExact();
    }
    public static long rateAt(long initialRate, long start, long timeScale, long now) {
        Ratio rate = evolve(new Ratio(BigInteger.valueOf(initialRate), DISPLAY_RATE_SCALE), start, timeScale, now);
        return rate.numerator.multiply(DISPLAY_RATE_SCALE).divide(rate.denominator).longValueExact();
    }
    public BigInteger balanceUnits(long now) {
        Ratio rate = ratio(now);
        return principalUnits.multiply(rate.numerator).divide(rate.denominator);
    }
    public BigInteger available(long now) { return balanceUnits(now).divide(UNIT); }
    public int availableUpTo(int limit, long now) {
        return limit <= 0 ? 0 : available(now).min(BigInteger.valueOf(limit)).intValue();
    }
    public int rateTenThousandthsPercent(long now) { return isEmpty() ? 0 : (int) (rate(now) / 1000); }

    /** Debit only the principal funding this withdrawal. Preserve the exact anchor and future rate. */
    public int withdraw(int requested, long now) {
        int extracted = availableUpTo(requested, now);
        if (extracted == 0) return 0;
        Ratio rate = ratio(now);
        BigInteger cost = ceilDiv(UNIT.multiply(BigInteger.valueOf(extracted)).multiply(rate.denominator), rate.numerator);
        principalUnits = principalUnits.subtract(cost).max(BigInteger.ZERO);
        return extracted;
    }
    public boolean isDust() {
        return !isEmpty() && principalUnits.multiply(NINETY_FIVE).compareTo(UNIT.multiply(HUNDRED)) <= 0;
    }
    public Snapshot snapshot() {
        return new Snapshot(principalUnits, anchorRate.numerator, anchorRate.denominator, anchorTime, timeScaleTicks);
    }
    public void restore(Snapshot data) {
        if (data.principalUnits().signum() < 0 || data.rateDenominator().signum() <= 0
                || data.rateNumerator().multiply(BigInteger.TWO).compareTo(data.rateDenominator()) < 0
                || data.rateNumerator().multiply(HUNDRED).compareTo(data.rateDenominator().multiply(NINETY_FIVE)) >= 0
                || data.anchorTime() < 0 || data.timeScaleTicks() < 1 || data.timeScaleTicks() > Integer.MAX_VALUE
                || capacityUnits != null && data.principalUnits().compareTo(capacityUnits) > 0) {
            throw new IllegalArgumentException("Invalid bank snapshot");
        }
        principalUnits = data.principalUnits();
        anchorRate = new Ratio(data.rateNumerator(), data.rateDenominator());
        anchorTime = data.anchorTime();
        timeScaleTicks = data.timeScaleTicks();
    }
    public void clear() { principalUnits = BigInteger.ZERO; }
    private static BigInteger ceilDiv(BigInteger numerator, BigInteger denominator) {
        return numerator.add(denominator).subtract(BigInteger.ONE).divide(denominator);
    }
}
