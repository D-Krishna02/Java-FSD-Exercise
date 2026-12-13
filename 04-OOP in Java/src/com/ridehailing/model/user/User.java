package com.ridehailing.model.user;

import com.ridehailing.model.common.Location;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Abstract base class for all platform users (Customer and Captain).
 */
public abstract class User {
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+91 \\d{5} \\d{5}$");

    private final String id;
    private String name;
    private String phone;
    private Location location;
    private int ratingCount;
    private int ratingTotal;

    protected User(String id, String name, String phone, Location location) {
        this(id, name, phone, location, 0, 0);
    }

    protected User(String id, String name, String phone, Location location, int ratingCount, int ratingTotal) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("User ID cannot be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("User name cannot be blank");
        }
        if (phone == null || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new IllegalArgumentException("Phone must match +91 XXXXX XXXXX format: " + phone);
        }
        if (ratingCount < 0 || ratingTotal < 0) {
            throw new IllegalArgumentException("Rating counts cannot be negative");
        }
        this.id = id.trim();
        this.name = name.trim();
        this.phone = phone.trim();
        this.location = location;
        this.ratingCount = ratingCount;
        this.ratingTotal = ratingTotal;
    }

    public abstract String getRole();

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public Location getLocation() {
        return location;
    }

    protected final void moveTo(Location newLocation) {
        this.location = Objects.requireNonNull(newLocation, "Location cannot be null");
    }

    public void receiveRating(int stars) {
        if (stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5 stars: " + stars);
        }
        this.ratingCount++;
        this.ratingTotal += stars;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public double getAverageRating() {
        return ratingCount == 0 ? 0.0 : (double) ratingTotal / ratingCount;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User other)) return false;
        return Objects.equals(this.id, other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        String ratingStr = ratingCount == 0 ? "No ratings" : String.format("%.2f★ (%d)", getAverageRating(), ratingCount);
        return getRole() + " " + id + " (" + name + ", " + ratingStr + ")";
    }
}
