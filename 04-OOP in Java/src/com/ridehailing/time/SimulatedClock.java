package com.ridehailing.time;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Deterministic simulated clock for reproducible ride-hailing runs.
 */
public final class SimulatedClock {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private LocalDateTime currentTime;

    public SimulatedClock(LocalDateTime initialTime) {
        this.currentTime = Objects.requireNonNull(initialTime, "Initial time cannot be null");
    }

    public LocalDateTime now() {
        return currentTime;
    }

    public void advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards: " + minutes);
        }
        this.currentTime = this.currentTime.plusMinutes(minutes);
    }

    public void advanceTo(LocalDateTime target) {
        Objects.requireNonNull(target, "Target time cannot be null");
        if (target.isBefore(this.currentTime)) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards from "
                    + currentTime + " to " + target);
        }
        this.currentTime = target;
    }

    public String formattedNow() {
        return currentTime.format(FORMATTER);
    }
}
