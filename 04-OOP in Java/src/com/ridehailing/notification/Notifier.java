package com.ridehailing.notification;

import com.ridehailing.model.user.User;

public interface Notifier {
    void notify(User recipient, RideEvent event, String message);

    default boolean handles(RideEvent event) {
        return true;
    }
}
