package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Seeds Chennai customers and captains for the simulated day.
 */
public final class ChennaiWorld {
    public final Customer arun;
    public final Customer priya;
    public final Customer karthik;
    public final Customer divya;

    public final Captain bikeCap1;
    public final Captain bikeCap2KycPending;
    public final Captain autoCap1ShortTrip;
    public final Captain autoCap2;
    public final Captain ecoCap1;
    public final Captain ecoCap2HighDues;
    public final Captain premCap1;
    public final Captain premCap2;

    public ChennaiWorld(CustomerService customerService, CaptainService captainService, LocalDateTime startTime) {
        // 4+ Customers
        this.arun = customerService.register("Arun", "+91 98401 11111", ChennaiPlaces.EGMORE,
                "arun@okhdfcbank", Money.of(1500));
        this.priya = customerService.register("Priya", "+91 98401 22222", ChennaiPlaces.T_NAGAR,
                "priya@okicici", Money.of(800));
        this.karthik = customerService.register("Karthik", "+91 98401 33333", ChennaiPlaces.CHENNAI_CENTRAL,
                "karthik@okaxis", Money.of(50));
        this.divya = customerService.register("Divya", "+91 98401 44444", ChennaiPlaces.ADYAR,
                "divya@oksbi", Money.of(600));

        // 8+ Captains (2 per vehicle type)
        this.bikeCap1 = captainService.register("Murugan", "+91 98402 10001",
                new Bike("TN-01-AB-1001", "Hero Splendor", "Black"));
        this.bikeCap2KycPending = captainService.register("Senthil", "+91 98402 10002",
                new Bike("TN-09-CD-1002", "Honda Shine", "Red"));

        // Auto captain 1 only takes short trips (<= 8 km)
        this.autoCap1ShortTrip = captainService.register("Babu", "+91 98402 20001",
                new Auto("TN-02-EF-2001", "Bajaj RE", "Yellow"), 8.0);
        this.autoCap2 = captainService.register("Velu", "+91 98402 20002",
                new Auto("TN-04-GH-2002", "Piaggio Ape", "Yellow"));

        this.ecoCap1 = captainService.register("Ramesh", "+91 98402 30001",
                new CabEconomy("TN-07-JK-3001", "Swift Dzire"));
        // Eco captain 2 is an existing captain with ₹480 opening dues (will cross ₹500 on next cash ride) and low ratings
        this.ecoCap2HighDues = captainService.registerExisting("Kumar", "+91 98402 30002",
                new CabEconomy("TN-10-LM-3002", "Hyundai Aura", "Silver"),
                60.0, 5, 17, Money.of(480));

        this.premCap1 = captainService.register("Prakash", "+91 98402 40001",
                new CabPremium("TN-09-NP-4001", "Toyota Innova", "White"));
        this.premCap2 = captainService.register("Suresh", "+91 98402 40002",
                new CabPremium("TN-11-QR-4002", "Kia Carens", "Grey"));

        // Verify KYC and put eligible captains online across Chennai
        try {
            captainService.verifyKyc(bikeCap1);
            captainService.goOnline(bikeCap1, ChennaiPlaces.EGMORE, startTime);

            // bikeCap2KycPending intentionally remains KYC_PENDING

            captainService.verifyKyc(autoCap1ShortTrip);
            captainService.goOnline(autoCap1ShortTrip, ChennaiPlaces.T_NAGAR, startTime);

            captainService.verifyKyc(autoCap2);
            captainService.goOnline(autoCap2, ChennaiPlaces.CHENNAI_CENTRAL, startTime);

            captainService.verifyKyc(ecoCap1);
            captainService.goOnline(ecoCap1, ChennaiPlaces.CHENNAI_CENTRAL, startTime);

            captainService.verifyKyc(ecoCap2HighDues);
            captainService.goOnline(ecoCap2HighDues, ChennaiPlaces.ADYAR, startTime);

            captainService.verifyKyc(premCap1);
            captainService.goOnline(premCap1, ChennaiPlaces.GUINDY, startTime);

            captainService.verifyKyc(premCap2);
            captainService.goOnline(premCap2, ChennaiPlaces.VELACHERY, startTime);
        } catch (CaptainNotEligibleException e) {
            throw new IllegalStateException("Failed to seed captains: " + e.getMessage(), e);
        }
    }

    public List<Customer> allCustomers() {
        return List.of(arun, priya, karthik, divya);
    }

    public List<Captain> allCaptains() {
        return List.of(bikeCap1, bikeCap2KycPending, autoCap1ShortTrip, autoCap2,
                ecoCap1, ecoCap2HighDues, premCap1, premCap2);
    }
}
