package com.ridehailing.app;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Simulates one working day in Chennai across all 12 required scenarios.
 */
public final class ChennaiRideApp {
    public static void main(String[] args) {
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 13, 8, 30));
        Random seededRandom = new Random(42L);

        CustomerService customerService = new CustomerService();
        CaptainService captainService = new CaptainService();
        FareService fareService = new FareService();
        MatchingService matchingService = new MatchingService(captainService);
        PaymentService paymentService = new PaymentService(seededRandom);
        EarningsService earningsService = new EarningsService();
        RatingService ratingService = new RatingService(captainService);
        NotificationLog notificationLog = new NotificationLog();

        List<Notifier> notifiers = List.of(
                new PushNotifier(notificationLog),
                new SmsNotifier(notificationLog),
                new WhatsAppNotifier(notificationLog)
        );
        RideService rideService = new RideService(
                matchingService, fareService, paymentService, earningsService, notifiers, seededRandom);

        ChennaiWorld world = new ChennaiWorld(customerService, captainService, clock.now());
        List<Ride> completedRides = new ArrayList<>();

        System.out.println("==========================================================");
        System.out.println("   CHENNAI RIDE APP — SIMULATED DAY (" + clock.formattedNow() + ")");
        System.out.println("==========================================================\n");

        // 1. Fare estimates for Egmore -> Tambaram at 9:10 AM
        clock.advanceTo(LocalDateTime.of(2026, 12, 13, 9, 10));
        System.out.println("1. FARE ESTIMATES: Egmore -> Tambaram at " + clock.formattedNow());
        Map<VehicleType, Integer> supplyMap = new EnumMap<>(VehicleType.class);
        for (VehicleType vt : VehicleType.values()) {
            supplyMap.put(vt, matchingService.countFreeCaptainsNear(ChennaiPlaces.EGMORE, vt, clock.now()));
        }
        for (FareEstimate est : fareService.estimateAll(
                ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM, clock.now(), 0, supplyMap)) {
            System.out.println("   " + est);
        }
        System.out.println();

        // 2. Happy path: Cab Economy Egmore -> Tambaram paid by Wallet
        System.out.println("2. HAPPY PATH: Cab Economy Egmore -> Tambaram (Wallet)");
        try {
            Ride r1 = rideService.bookRide(world.arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET, clock.now());
            System.out.println("   Offer Log:");
            for (String line : matchingService.getLastOfferLog()) {
                System.out.println("     " + line);
            }
            clock.advanceTo(r1.getExpectedArrivalTime());
            rideService.arriveAtPickup(r1, clock.now());
            clock.advanceMinutes(2);
            String otp = r1.revealOtpTo(world.arun);
            rideService.startRide(r1, otp, clock.now());
            clock.advanceTo(r1.getExpectedDropTime());
            rideService.completeAndPay(r1, clock.now());
            completedRides.add(r1);
            System.out.println(r1.timelineAsText());
            System.out.println(r1.getReceipt());
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 3. Rejections: long trip (T. Nagar -> Tambaram) rejected by autoCap1ShortTrip (max 8 km), accepted by autoCap2
        clock.advanceMinutes(10);
        System.out.println("3. REJECTIONS: Long Auto trip T. Nagar -> Tambaram (" + clock.formattedNow() + ")");
        try {
            Ride r2 = rideService.bookRide(world.priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.TAMBARAM,
                    VehicleType.AUTO, 2, PaymentMethod.WALLET, clock.now());
            for (String line : matchingService.getLastOfferLog()) {
                System.out.println("   " + line);
            }
            clock.advanceTo(r2.getExpectedArrivalTime());
            rideService.arriveAtPickup(r2, clock.now());
            clock.advanceMinutes(1);
            rideService.startRide(r2, r2.revealOtpTo(world.priya), clock.now());
            clock.advanceTo(r2.getExpectedDropTime());
            rideService.completeAndPay(r2, clock.now());
            completedRides.add(r2);
            System.out.println("   Completed by " + r2.getCaptain().getName() + " | Total: " + r2.getReceipt().getTotal());
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 4. Late cancellation: customer cancels 4 minutes after assignment; fee appears on next ride
        clock.advanceMinutes(10);
        System.out.println("4. LATE CANCELLATION & FEE CARRY-FORWARD (" + clock.formattedNow() + ")");
        try {
            world.priya.updateLocation(ChennaiPlaces.T_NAGAR);
            Ride r3 = rideService.bookRide(world.priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.KOYAMBEDU,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET, clock.now());
            clock.advanceMinutes(4);
            Money fee = rideService.cancelByCustomer(r3, clock.now());
            System.out.println("   Cancelled " + r3.getId() + " after 4 min -> Late fee: " + fee);
            System.out.println("   Priya outstanding fees: " + world.priya.getTotalOutstandingFees());

            clock.advanceMinutes(5);
            Ride r4 = rideService.bookRide(world.priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.KOYAMBEDU,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET, clock.now());
            clock.advanceTo(r4.getExpectedArrivalTime());
            rideService.arriveAtPickup(r4, clock.now());
            clock.advanceMinutes(1);
            rideService.startRide(r4, r4.revealOtpTo(world.priya), clock.now());
            clock.advanceTo(r4.getExpectedDropTime());
            rideService.completeAndPay(r4, clock.now());
            completedRides.add(r4);
            System.out.println("   Next ride " + r4.getId() + " carried fee "
                    + r4.getReceipt().getPreviousFeesTotal() + " -> Total: " + r4.getReceipt().getTotal());
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 5. No-show: captain waits 5 minutes and cancels; fee carried forward
        clock.advanceMinutes(10);
        System.out.println("5. NO-SHOW & FEE CARRY-FORWARD (" + clock.formattedNow() + ")");
        try {
            // Reposition autoCap2 back to Chennai Central for afternoon shift
            captainService.goOffline(world.autoCap2);
            captainService.goOnline(world.autoCap2, ChennaiPlaces.CHENNAI_CENTRAL, clock.now());

            world.karthik.updateLocation(ChennaiPlaces.CHENNAI_CENTRAL);
            Ride r5 = rideService.bookRide(world.karthik, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.EGMORE,
                    VehicleType.AUTO, 1, PaymentMethod.CASH, clock.now());
            clock.advanceTo(r5.getExpectedArrivalTime());
            rideService.arriveAtPickup(r5, clock.now());
            clock.advanceMinutes(5);
            Money noShowFee = rideService.cancelNoShowByCaptain(r5, clock.now());
            System.out.println("   No-show on " + r5.getId() + " -> Fee: " + noShowFee
                    + " (owed to " + r5.getCaptain().getName() + ")");
            System.out.println("   Karthik outstanding fees: " + world.karthik.getTotalOutstandingFees());
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 6. Wrong OTP twice, then right; then separate ride with 3 wrong OTPs (auto-cancelled)
        clock.advanceMinutes(10);
        System.out.println("6. OTP VERIFICATION (2 wrong + 1 right, then 3 wrong auto-cancel)");
        try {
            world.arun.updateLocation(ChennaiPlaces.EGMORE);
            Ride r6 = rideService.bookRide(world.arun, ChennaiPlaces.EGMORE, ChennaiPlaces.CHENNAI_CENTRAL,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET, clock.now());
            clock.advanceTo(r6.getExpectedArrivalTime());
            rideService.arriveAtPickup(r6, clock.now());
            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    rideService.startRide(r6, "0000", clock.now());
                } catch (RideHailingException otpEx) {
                    System.out.println("   Attempt " + attempt + " [Handled]: " + otpEx.getMessage());
                }
            }
            rideService.startRide(r6, r6.revealOtpTo(world.arun), clock.now());
            System.out.println("   Attempt 3 succeeded! Ride " + r6.getId() + " is " + r6.getStatus());
            clock.advanceTo(r6.getExpectedDropTime());
            rideService.completeAndPay(r6, clock.now());
            completedRides.add(r6);

            // Separate ride with 3 wrong OTPs
            clock.advanceMinutes(10);
            world.arun.updateLocation(ChennaiPlaces.CHENNAI_CENTRAL);
            Ride r7 = rideService.bookRide(world.arun, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.T_NAGAR,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET, clock.now());
            clock.advanceTo(r7.getExpectedArrivalTime());
            rideService.arriveAtPickup(r7, clock.now());
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    rideService.startRide(r7, "9999", clock.now());
                } catch (RideHailingException otpEx) {
                    System.out.println("   Ride " + r7.getId() + " wrong OTP #" + attempt + ": " + otpEx.getMessage());
                }
            }
            System.out.println("   Ride " + r7.getId() + " final status: " + r7.getStatus()
                    + " (" + r7.getCancellationReason() + ", fee " + r7.getCancellationFee() + ")");
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 7. Change destination mid-trip and end early on another ride
        clock.advanceMinutes(10);
        System.out.println("7. CHANGE DESTINATION & END EARLY (" + clock.formattedNow() + ")");
        try {
            world.divya.updateLocation(ChennaiPlaces.GUINDY);
            Ride r8 = rideService.bookRide(world.divya, ChennaiPlaces.GUINDY, ChennaiPlaces.CHENNAI_AIRPORT,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.WALLET, clock.now());
            clock.advanceTo(r8.getExpectedArrivalTime());
            rideService.arriveAtPickup(r8, clock.now());
            clock.advanceMinutes(1);
            rideService.startRide(r8, r8.revealOtpTo(world.divya), clock.now());
            clock.advanceMinutes(4);
            rideService.changeDestination(r8, ChennaiPlaces.CHROMEPET, clock.now());
            clock.advanceTo(r8.getExpectedDropTime());
            rideService.completeAndPay(r8, clock.now());
            completedRides.add(r8);
            System.out.println(String.format("   Changed destination ride %s: %.2f km, Total: %s",
                    r8.getId(), r8.actualDistanceKm(), r8.getReceipt().getTotal()));

            // End early on another ride
            clock.advanceMinutes(10);
            world.divya.updateLocation(ChennaiPlaces.VELACHERY);
            Ride r9 = rideService.bookRide(world.divya, ChennaiPlaces.VELACHERY, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_PREMIUM, 1, PaymentMethod.WALLET, clock.now());
            clock.advanceTo(r9.getExpectedArrivalTime());
            rideService.arriveAtPickup(r9, clock.now());
            clock.advanceMinutes(1);
            rideService.startRide(r9, r9.revealOtpTo(world.divya), clock.now());
            clock.advanceMinutes(5);
            rideService.endEarly(r9, clock.now());
            rideService.completeAndPay(r9, clock.now());
            completedRides.add(r9);
            System.out.println(String.format("   Ended early ride %s: %.2f km, Total: %s",
                    r9.getId(), r9.actualDistanceKm(), r9.getReceipt().getTotal()));
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 8. UPI failure during bank outage -> PAYMENT_PENDING -> booking refused -> retry with Cash succeeds
        clock.advanceMinutes(10);
        System.out.println("8. UPI BANK OUTAGE -> PAYMENT_PENDING -> BOOKING REFUSED -> CASH RETRY");
        try {
            paymentService.setBankOutage("okicici", true);
            world.priya.updateLocation(ChennaiPlaces.KOYAMBEDU);
            Ride r10 = rideService.bookRide(world.priya, ChennaiPlaces.KOYAMBEDU, ChennaiPlaces.ANNA_NAGAR,
                    VehicleType.AUTO, 1, PaymentMethod.UPI, clock.now());
            clock.advanceTo(r10.getExpectedArrivalTime());
            rideService.arriveAtPickup(r10, clock.now());
            clock.advanceMinutes(1);
            rideService.startRide(r10, r10.revealOtpTo(world.priya), clock.now());
            clock.advanceTo(r10.getExpectedDropTime());
            PaymentStatus upiStatus = rideService.completeAndPay(r10, clock.now());
            System.out.println("   UPI Payment Status: " + upiStatus + " | Ride status: " + r10.getStatus());

            // Try booking another ride while PAYMENT_PENDING
            try {
                world.priya.updateLocation(ChennaiPlaces.ANNA_NAGAR);
                rideService.bookRide(world.priya, ChennaiPlaces.ANNA_NAGAR, ChennaiPlaces.EGMORE,
                        VehicleType.AUTO, 1, PaymentMethod.CASH, clock.now());
            } catch (RideHailingException pendingEx) {
                System.out.println("   Booking refused [Handled]: " + pendingEx.getMessage());
            }

            // Retry with Cash
            PaymentStatus retryStatus = rideService.retryPayment(r10, PaymentMethod.CASH, clock.now());
            completedRides.add(r10);
            System.out.println("   Retry with Cash: " + retryStatus + " | Ride status: " + r10.getStatus());
            paymentService.setBankOutage("okicici", false);
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 9. Cash dues: ecoCap2HighDues (opens at ₹480 dues) crosses ₹500 and is skipped for next cash ride
        clock.advanceMinutes(10);
        System.out.println("9. CASH DUES LIMIT (> ₹500) (" + clock.formattedNow() + ")");
        try {
            // Reposition ecoCap1 to Adyar so he is available for the second cash ride
            captainService.goOffline(world.ecoCap1);
            captainService.goOnline(world.ecoCap1, ChennaiPlaces.ADYAR, clock.now());

            world.divya.updateLocation(ChennaiPlaces.ADYAR);
            Ride r11 = rideService.bookRide(world.divya, ChennaiPlaces.ADYAR, ChennaiPlaces.PERUNGUDI,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.CASH, clock.now());
            clock.advanceTo(r11.getExpectedArrivalTime());
            rideService.arriveAtPickup(r11, clock.now());
            clock.advanceMinutes(1);
            rideService.startRide(r11, r11.revealOtpTo(world.divya), clock.now());
            clock.advanceTo(r11.getExpectedDropTime());
            rideService.completeAndPay(r11, clock.now());
            completedRides.add(r11);
            System.out.println("   Captain " + r11.getCaptain().getName() + " new dues: " + r11.getCaptain().getDuesOwed()
                    + " (blockedForCash=" + r11.getCaptain().isBlockedForCash() + ")");

            // Next cash ride near Perungudi skips ecoCap2HighDues and assigns ecoCap1
            clock.advanceMinutes(10);
            world.divya.updateLocation(ChennaiPlaces.PERUNGUDI);
            Ride r12 = rideService.bookRide(world.divya, ChennaiPlaces.PERUNGUDI, ChennaiPlaces.SHOLINGANALLUR,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.CASH, clock.now());
            for (String line : matchingService.getLastOfferLog()) {
                System.out.println("   " + line);
            }
            clock.advanceTo(r12.getExpectedArrivalTime());
            rideService.arriveAtPickup(r12, clock.now());
            clock.advanceMinutes(1);
            rideService.startRide(r12, r12.revealOtpTo(world.divya), clock.now());
            clock.advanceTo(r12.getExpectedDropTime());
            rideService.completeAndPay(r12, clock.now());
            completedRides.add(r12);
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 10. Night ride at 11:30 PM with FIRSTRIDE coupon (also clears Karthik's ₹30 no-show fee)
        clock.advanceTo(LocalDateTime.of(2026, 12, 13, 23, 30));
        System.out.println("10. NIGHT RIDE AT 11:30 PM WITH FIRSTRIDE (" + clock.formattedNow() + ")");
        try {
            world.karthik.updateLocation(ChennaiPlaces.CHENNAI_CENTRAL);
            Ride r13 = rideService.bookRide(world.karthik, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.TAMBARAM,
                    VehicleType.AUTO, 1, PaymentMethod.CASH, "FIRSTRIDE", clock.now());
            clock.advanceTo(r13.getExpectedArrivalTime());
            rideService.arriveAtPickup(r13, clock.now());
            clock.advanceMinutes(2);
            rideService.startRide(r13, r13.revealOtpTo(world.karthik), clock.now());
            clock.advanceTo(r13.getExpectedDropTime());
            rideService.completeAndPay(r13, clock.now());
            completedRides.add(r13);
            System.out.println(r13.getReceipt());
        } catch (RideHailingException e) {
            System.out.println("   [Handled] " + e.getMessage());
        }
        System.out.println();

        // 11. Ratings for every completed ride, leaderboard & flagged captains
        System.out.println("11. RATINGS, LEADERBOARD & FLAGGED CAPTAINS");
        for (Ride r : completedRides) {
            if (r.getStatus() == RideStatus.COMPLETED) {
                try {
                    int capStars = r.getCaptain().equals(world.ecoCap2HighDues) ? 3 : 5;
                    ratingService.rateCaptain(r, r.getRequest().getCustomer(), capStars);
                    ratingService.rateCustomer(r, r.getCaptain(), 5);
                } catch (RideHailingException e) {
                    System.out.println("   [Handled] " + e.getMessage());
                }
            }
        }
        System.out.println("   Captain Leaderboard:");
        for (Captain c : ratingService.leaderboard()) {
            System.out.printf("     %s (%s): %.2f★ (%d ratings), acceptance=%d%%%n",
                    c.getId(), c.getName(), c.getAverageRating(), c.getRatingCount(), c.getAcceptanceRatePercent());
        }
        System.out.println("   Flagged Captains (avg < 4.0 with >= 5 ratings):");
        for (Captain c : ratingService.flaggedCaptains()) {
            System.out.printf("     FLAGGED: %s (%s) — %.2f★ (%d ratings)%n",
                    c.getId(), c.getName(), c.getAverageRating(), c.getRatingCount());
        }
        System.out.println();

        // 12. End-of-day earnings report
        earningsService.printReport(clock.now().toLocalDate());
    }
}
