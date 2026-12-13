package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Customer user with UPI ID, Wallet balance, ride history, coupons, and outstanding fees.
 */
public final class Customer extends User {
    private static int nextId = 1001;
    private static final Money MAX_TOP_UP = Money.of(10000);

    private final String upiId;
    private Money walletBalance;
    private final List<Ride> rideHistory = new ArrayList<>();
    private final List<OutstandingFee> outstandingFees = new ArrayList<>();
    private final Set<String> usedCoupons = new HashSet<>();

    public Customer(String name, String phone, Location location, String upiId) {
        this(name, phone, location, upiId, Money.ZERO);
    }

    public Customer(String name, String phone, Location location, String upiId, Money initialWallet) {
        super("CUS-" + (nextId++), name, phone, location);
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("UPI ID must contain '@': " + upiId);
        }
        this.upiId = upiId.trim();
        this.walletBalance = Objects.requireNonNull(initialWallet, "Initial wallet balance cannot be null");
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    public String getUpiId() {
        return upiId;
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public void topUpWallet(Money amount) {
        Objects.requireNonNull(amount, "Top-up amount cannot be null");
        if (amount.isZero()) {
            throw new IllegalArgumentException("Top-up amount must be positive");
        }
        if (amount.isGreaterThan(MAX_TOP_UP)) {
            throw new IllegalArgumentException("Top-up cannot exceed " + MAX_TOP_UP + " per transaction");
        }
        this.walletBalance = this.walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        Objects.requireNonNull(amount, "Debit amount cannot be null");
        if (walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(
                    "Insufficient wallet balance: have " + walletBalance + ", need " + amount,
                    walletBalance, amount);
        }
        this.walletBalance = this.walletBalance.minus(amount);
    }

    public void updateLocation(Location newLocation) {
        moveTo(newLocation);
    }

    public void addRideToHistory(Ride ride) {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (!rideHistory.contains(ride)) {
            rideHistory.add(ride);
        }
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public void addOutstandingFee(OutstandingFee fee) {
        Objects.requireNonNull(fee, "Fee cannot be null");
        outstandingFees.add(fee);
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }

    public Money getTotalOutstandingFees() {
        Money total = Money.ZERO;
        for (OutstandingFee fee : outstandingFees) {
            total = total.plus(fee.getAmount());
        }
        return total;
    }

    public List<OutstandingFee> consumeOutstandingFees() {
        List<OutstandingFee> copy = new ArrayList<>(outstandingFees);
        outstandingFees.clear();
        return copy;
    }

    public boolean hasUsedCoupon(String code) {
        return code != null && usedCoupons.contains(code.trim().toUpperCase());
    }

    public void markCouponUsed(String code) {
        if (code != null && !code.isBlank()) {
            usedCoupons.add(code.trim().toUpperCase());
        }
    }
}
