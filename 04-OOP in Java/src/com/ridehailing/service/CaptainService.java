package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CaptainService {
    private final Map<String, Captain> captains = new LinkedHashMap<>();

    public Captain register(String name, String phone, Vehicle vehicle) {
        Captain captain = new Captain(name, phone, vehicle);
        captains.put(captain.getId(), captain);
        return captain;
    }

    public Captain register(String name, String phone, Vehicle vehicle, double maxPreferredTripKm) {
        Captain captain = new Captain(name, phone, vehicle, maxPreferredTripKm);
        captains.put(captain.getId(), captain);
        return captain;
    }

    public Captain registerExisting(String name, String phone, Vehicle vehicle, double maxPreferredTripKm,
                                    int ratingCount, int ratingTotal, Money openingDues) {
        Captain captain = new Captain(name, phone, vehicle, maxPreferredTripKm, ratingCount, ratingTotal, openingDues);
        captains.put(captain.getId(), captain);
        return captain;
    }

    public void verifyKyc(Captain captain) {
        captain.verifyKyc();
    }

    public void goOnline(Captain captain, Location location, LocalDateTime time) throws CaptainNotEligibleException {
        captain.goOnline(location, time);
    }

    public void goOffline(Captain captain) throws CaptainBusyException {
        captain.goOffline();
    }

    public Money settleDues(Captain captain) {
        return captain.settleDues();
    }

    public Captain findById(String id) {
        return captains.get(id);
    }

    public List<Captain> allCaptains() {
        return Collections.unmodifiableList(new ArrayList<>(captains.values()));
    }
}
