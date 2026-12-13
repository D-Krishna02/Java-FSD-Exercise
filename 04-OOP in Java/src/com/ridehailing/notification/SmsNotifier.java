package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public final class SmsNotifier implements Notifier {
    private static final Set<RideEvent> IMPORTANT_EVENTS = EnumSet.of(
            RideEvent.CAPTAIN_ASSIGNED,
            RideEvent.RIDE_COMPLETED,
            RideEvent.PAYMENT_SUCCESS,
            RideEvent.PAYMENT_FAILED,
            RideEvent.RIDE_CANCELLED
    );

    private final NotificationLog log;

    public SmsNotifier(NotificationLog log) {
        this.log = Objects.requireNonNull(log, "NotificationLog cannot be null");
    }

    @Override
    public boolean handles(RideEvent event) {
        return IMPORTANT_EVENTS.contains(event);
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        if (handles(event)) {
            log.record("SMS", recipient, event, message);
        }
    }
}
