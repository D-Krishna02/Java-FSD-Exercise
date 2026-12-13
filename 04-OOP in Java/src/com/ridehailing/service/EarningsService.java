package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Tracks per-captain, per-day earnings and guarantees balanced books to the paisa.
 */
public final class EarningsService {
    public static final int COMMISSION_PERCENT = 20;

    public static final class DayEarnings {
        private final Captain captain;
        private final LocalDate date;
        private int ridesCompleted;
        private Money grossRideEarnings = Money.ZERO;
        private Money noShowFeesEarned = Money.ZERO;
        private Money commissionDeducted = Money.ZERO;
        private Money cashCollected = Money.ZERO;
        private Money digitalCollected = Money.ZERO;
        private Money duesAdded = Money.ZERO;

        private DayEarnings(Captain captain, LocalDate date) {
            this.captain = captain;
            this.date = date;
        }

        public Captain getCaptain() { return captain; }
        public LocalDate getDate() { return date; }
        public int getRidesCompleted() { return ridesCompleted; }
        public Money getGrossRideEarnings() { return grossRideEarnings; }
        public Money getNoShowFeesEarned() { return noShowFeesEarned; }
        public Money getCommissionDeducted() { return commissionDeducted; }
        public Money getCashCollected() { return cashCollected; }
        public Money getDigitalCollected() { return digitalCollected; }
        public Money getDuesAdded() { return duesAdded; }
        public Money getTotalEarned() { return grossRideEarnings.plus(noShowFeesEarned); }
    }

    private final Map<LocalDate, Map<String, DayEarnings>> ledger = new LinkedHashMap<>();
    private Money totalPaidByCustomers = Money.ZERO;
    private Money totalCaptainEarnings = Money.ZERO;
    private Money totalPlatformCommission = Money.ZERO;
    private Money totalGst = Money.ZERO;
    private Money totalCashCollected = Money.ZERO;
    private Money totalDigitalCollected = Money.ZERO;

    private DayEarnings getOrCreate(Captain captain, LocalDate date) {
        return ledger
                .computeIfAbsent(date, d -> new LinkedHashMap<>())
                .computeIfAbsent(captain.getId(), id -> new DayEarnings(captain, date));
    }

    public void recordRidePayment(Ride ride, PaymentMethod method, LocalDateTime at) {
        Objects.requireNonNull(ride, "Ride cannot be null");
        FareReceipt receipt = Objects.requireNonNull(ride.getReceipt(), "Receipt cannot be null");
        Captain rideCaptain = Objects.requireNonNull(ride.getCaptain(), "Ride captain cannot be null");
        LocalDate date = at.toLocalDate();

        Money netRideAmount = receipt.getNetRideAmount();
        Money rideCommission = netRideAmount.percent(COMMISSION_PERCENT);
        Money rideCaptainShare = netRideAmount.minus(rideCommission);

        DayEarnings rideCaptainDay = getOrCreate(rideCaptain, date);
        rideCaptainDay.ridesCompleted++;
        rideCaptainDay.grossRideEarnings = rideCaptainDay.grossRideEarnings.plus(rideCaptainShare);
        rideCaptainDay.commissionDeducted = rideCaptainDay.commissionDeducted.plus(rideCommission);

        Money totalFeeCaptainShare = Money.ZERO;
        Money totalFeeCommission = Money.ZERO;

        for (OutstandingFee fee : receipt.getPreviousFees()) {
            Money feeComm = fee.getAmount().percent(COMMISSION_PERCENT);
            Money feeShare = fee.getAmount().minus(feeComm);

            DayEarnings feeCaptainDay = getOrCreate(fee.getOwedToCaptain(), date);
            feeCaptainDay.noShowFeesEarned = feeCaptainDay.noShowFeesEarned.plus(feeShare);
            feeCaptainDay.commissionDeducted = feeCaptainDay.commissionDeducted.plus(feeComm);

            totalFeeCaptainShare = totalFeeCaptainShare.plus(feeShare);
            totalFeeCommission = totalFeeCommission.plus(feeComm);
        }

        Money totalPaid = receipt.getTotal();
        Money gst = receipt.getGst();

        totalPaidByCustomers = totalPaidByCustomers.plus(totalPaid);
        totalCaptainEarnings = totalCaptainEarnings.plus(rideCaptainShare).plus(totalFeeCaptainShare);
        totalPlatformCommission = totalPlatformCommission.plus(rideCommission).plus(totalFeeCommission);
        totalGst = totalGst.plus(gst);

        if (method == PaymentMethod.CASH) {
            totalCashCollected = totalCashCollected.plus(totalPaid);
            rideCaptainDay.cashCollected = rideCaptainDay.cashCollected.plus(totalPaid);
            Money duesToAdd = totalPaid.minus(rideCaptainShare);
            rideCaptain.addDues(duesToAdd);
            rideCaptainDay.duesAdded = rideCaptainDay.duesAdded.plus(duesToAdd);
        } else {
            totalDigitalCollected = totalDigitalCollected.plus(totalPaid);
            rideCaptainDay.digitalCollected = rideCaptainDay.digitalCollected.plus(totalPaid);
        }
    }

    public boolean isBalanced() {
        Money splitSum = totalCaptainEarnings.plus(totalPlatformCommission).plus(totalGst);
        Money channelSum = totalCashCollected.plus(totalDigitalCollected);
        return totalPaidByCustomers.equals(splitSum) && totalPaidByCustomers.equals(channelSum);
    }

    public Money getTotalPaidByCustomers() { return totalPaidByCustomers; }
    public Money getTotalCaptainEarnings() { return totalCaptainEarnings; }
    public Money getTotalPlatformCommission() { return totalPlatformCommission; }
    public Money getTotalGst() { return totalGst; }
    public Money getTotalCashCollected() { return totalCashCollected; }
    public Money getTotalDigitalCollected() { return totalDigitalCollected; }

    public Map<String, DayEarnings> getDayLedger(LocalDate date) {
        return Collections.unmodifiableMap(ledger.getOrDefault(date, Map.of()));
    }

    public void printReport(LocalDate date) {
        System.out.println("=== END-OF-DAY EARNINGS REPORT (" + date + ") ===");
        Map<String, DayEarnings> dayMap = getDayLedger(date);
        for (DayEarnings de : dayMap.values()) {
            System.out.printf("  %s (%s): rides=%d | rideEarn=%s | feeEarn=%s | totalEarn=%s | comm=%s | cash=%s | digital=%s | currentDues=%s%n",
                    de.getCaptain().getId(), de.getCaptain().getName(), de.getRidesCompleted(),
                    de.getGrossRideEarnings(), de.getNoShowFeesEarned(), de.getTotalEarned(),
                    de.getCommissionDeducted(), de.getCashCollected(), de.getDigitalCollected(),
                    de.getCaptain().getDuesOwed());
        }
        System.out.println("--------------------------------------------------");
        System.out.println("  Total Paid by Customers : " + totalPaidByCustomers);
        System.out.println("  Total Captain Earnings  : " + totalCaptainEarnings);
        System.out.println("  Total Platform Comm(20%): " + totalPlatformCommission);
        System.out.println("  Total GST (5%)          : " + totalGst);
        System.out.println("  Cash Collected          : " + totalCashCollected);
        System.out.println("  Digital Collected       : " + totalDigitalCollected);
        System.out.println("  Books balanced          : " + (isBalanced() ? "YES" : "NO"));
    }
}
