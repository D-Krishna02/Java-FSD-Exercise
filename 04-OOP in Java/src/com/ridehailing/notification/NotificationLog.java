package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stores every notification sent so it can be inspected per user.
 */
public final class NotificationLog {
    private final Map<String, List<String>> entriesByUserId = new LinkedHashMap<>();

    public void record(String channel, User recipient, RideEvent event, String message) {
        String entry = "[" + channel + "][" + event + "] " + message;
        entriesByUserId.computeIfAbsent(recipient.getId(), k -> new ArrayList<>()).add(entry);
    }

    public List<String> getMessagesFor(User user) {
        return Collections.unmodifiableList(entriesByUserId.getOrDefault(user.getId(), List.of()));
    }

    public void printForUser(User user) {
        System.out.println("Notifications for " + user.getName() + " (" + user.getId() + "):");
        for (String msg : getMessagesFor(user)) {
            System.out.println("  " + msg);
        }
    }
}
