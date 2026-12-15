package com.moakiee.pigmeecraft.logic.bank;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class PigmeeBankLedgerTest {
    private static final long DAY = 24_000;
    private static final long SCALE = PigmeeBankLedger.DEFAULT_TIME_SCALE_TICKS;
    private static BigInteger units(long amount) { return PigmeeBankLedger.UNIT.multiply(BigInteger.valueOf(amount)); }

    @Test void exchangesOnlyCompleteGroupsOfUnspentPrincipal() {
        var bank = new PigmeeBankLedger();
        assertTrue(bank.deposit(Long.MAX_VALUE - 1, 0, SCALE));
        assertEquals(BigInteger.ZERO, bank.exchangePrincipal(Long.MAX_VALUE));
        assertTrue(bank.deposit(1, 0, SCALE));
        assertEquals(BigInteger.ONE, bank.exchangePrincipal(Long.MAX_VALUE));
        assertTrue(bank.isEmpty());
        assertTrue(bank.deposit(Long.MAX_VALUE, 1, SCALE));
        assertTrue(bank.deposit(Long.MAX_VALUE, 1, SCALE));
        assertTrue(bank.deposit(7, 1, SCALE));
        assertEquals(BigInteger.TWO, bank.exchangePrincipal(Long.MAX_VALUE));
        assertEquals(units(7), bank.principalUnits());
        assertEquals(3, bank.available(1).intValueExact());
        assertEquals(1, bank.withdraw(1, 1));
        assertTrue(bank.deposit(Long.MAX_VALUE - 6, 1, SCALE));
        assertEquals(BigInteger.ZERO, bank.exchangePrincipal(Long.MAX_VALUE));
        assertFalse(new PigmeeBankLedger(100).deposit(Long.MAX_VALUE, 0, SCALE));
    }

    @Test void tenDaysReachesEightyPercentAndNeverExceedsNinetyFive() {
        var bank = new PigmeeBankLedger();
        bank.deposit(100, 0, SCALE);
        assertEquals(50, bank.available(0).intValueExact());
        assertEquals(800_000, bank.rateTenThousandthsPercent(10 * DAY));
        assertEquals(80, bank.available(10 * DAY).intValueExact());
        assertEquals(94, bank.available(Long.MAX_VALUE).intValueExact());
        long previous = bank.rate(0), gain = Long.MAX_VALUE;
        for (int day = 1; day <= 100; day++) {
            long next = bank.rate(day * DAY), difference = next - previous;
            assertTrue(difference > 0 && difference <= gain);
            previous = next; gain = difference;
        }
    }
    @Test void initialQuantityDoesNotChangeTheCurve() {
        var small = new PigmeeBankLedger(); var large = new PigmeeBankLedger();
        small.deposit(1, 0, SCALE); large.deposit(Integer.MAX_VALUE, 0, SCALE);
        for (long tick : new long[]{0, 1, DAY, 10 * DAY, Long.MAX_VALUE}) assertEquals(small.rate(tick), large.rate(tick));
    }
    @Test void newDepositsLowerTheWeightedOverallRate() {
        var bank = new PigmeeBankLedger();
        bank.deposit(100, 0, SCALE);
        bank.deposit(100, 10 * DAY, SCALE);
        assertEquals(650_000, bank.rateTenThousandthsPercent(10 * DAY));
        assertEquals(130, bank.available(10 * DAY).intValueExact());
    }
    @Test void userExampleWithdrawTwentyFiveLeavesFiftyPrincipal() {
        var bank = new PigmeeBankLedger(); bank.deposit(100, 0, SCALE);
        assertEquals(25, bank.withdraw(25, 0));
        assertEquals(units(50), bank.principalUnits());
        assertEquals(500_000, bank.rateTenThousandthsPercent(0));
        assertEquals(40, bank.available(10 * DAY).intValueExact());
        assertEquals(47, bank.available(Long.MAX_VALUE).intValueExact());
    }
    @Test void agedPartialWithdrawalKeepsRateAndFutureTiming() {
        var bank = new PigmeeBankLedger(); bank.deposit(100, 0, SCALE);
        long current = bank.rate(10 * DAY), later = bank.rate(20 * DAY);
        assertEquals(20, bank.withdraw(20, 10 * DAY));
        assertEquals(units(75), bank.principalUnits());
        assertEquals(current, bank.rate(10 * DAY));
        assertEquals(later, bank.rate(20 * DAY));
    }
    @Test void fractionsRemainAvailableForLaterDepositsWithoutOverpaying() {
        var bank = new PigmeeBankLedger(); bank.deposit(64, 0, SCALE);
        long rate = bank.rate(5 * DAY);
        int taken = bank.withdraw(100, 5 * DAY);
        assertEquals(rate, bank.rate(5 * DAY));
        assertTrue(bank.isDust());
        assertEquals(0, bank.withdraw(100, Long.MAX_VALUE));
        bank.deposit(64, 5 * DAY, SCALE);
        assertTrue(bank.available(5 * DAY).intValueExact() >= 32);
        assertTrue(taken + bank.available(Long.MAX_VALUE).intValueExact() <= 128 * .95);
    }
    @Test void unlimitedCountsAndSaveSnapshotsExceedLongWithoutTruncation() {
        var bank = new PigmeeBankLedger();
        BigInteger huge = BigInteger.TEN.pow(80);
        bank.addAtRate(huge.multiply(PigmeeBankLedger.UNIT), PigmeeBankLedger.INITIAL_RATE, 0, SCALE);
        bank.deposit(64, 0, SCALE);
        assertEquals(huge.add(BigInteger.valueOf(64)).multiply(PigmeeBankLedger.UNIT), bank.principalUnits());
        assertEquals(64, bank.withdraw(64, 0));
        var restored = new PigmeeBankLedger(); restored.restore(bank.snapshot());
        assertEquals(bank.snapshot(), restored.snapshot());
        assertEquals(huge.subtract(BigInteger.valueOf(64)).divide(BigInteger.TWO), restored.available(0));
    }
    @Test void tinyTopUpOfHugeAgedAccountDoesNotLoseItsExistingBalance() {
        var bank = new PigmeeBankLedger();
        bank.addAtRate(BigInteger.TEN.pow(80).multiply(PigmeeBankLedger.UNIT), 800_000_000, 0, SCALE);
        BigInteger before = bank.balanceUnits(DAY);
        bank.deposit(1, DAY, SCALE);
        BigInteger expected = before.add(PigmeeBankLedger.UNIT.divide(BigInteger.TWO));
        assertTrue(bank.balanceUnits(DAY).subtract(expected).abs().compareTo(BigInteger.TWO) <= 0);
        assertTrue(bank.snapshot().rateDenominator().toString().length() < 110);
    }
    @Test void fluidCapacityCountsRemainingPrincipalAndRejectsOverflow() {
        var bank = new PigmeeBankLedger(8_192_000);
        assertEquals(8_192_000, bank.roomUpTo(Integer.MAX_VALUE));
        assertTrue(bank.deposit(8_192_000, 0, SCALE));
        assertFalse(bank.deposit(1, 0, SCALE));
        assertEquals(4_096_000, bank.available(0).intValueExact());
        assertEquals(1000, bank.withdraw(1000, 0));
        assertEquals(2000, bank.roomUpTo(Integer.MAX_VALUE));
    }
    @Test void backwardsTimeAndRepeatedWithdrawalsCannotCreateFunds() {
        var bank = new PigmeeBankLedger(); bank.deposit(100, 100, SCALE);
        assertEquals(50, bank.available(Long.MIN_VALUE).intValueExact());
        assertEquals(50, bank.withdraw(100, 100));
        assertEquals(0, bank.withdraw(100, Long.MAX_VALUE));
        assertTrue(bank.isEmpty());
    }
    @Test void repeatedPartialWithdrawalsStayUnderLifetimeNinetyFivePercentCap() {
        var bank = new PigmeeBankLedger(); bank.deposit(10000, 0, SCALE);
        int paid = 0;
        for (int day = 1; day <= 100; day++) {
            long rate = bank.rate(day * DAY);
            paid += bank.withdraw(17, day * DAY);
            assertEquals(rate, bank.rate(day * DAY));
        }
        assertTrue(paid + bank.available(Long.MAX_VALUE).intValueExact() <= 9500);
    }
}
