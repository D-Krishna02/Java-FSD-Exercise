package com.example.approval.model.enums;

/**
 * Role stored with an actor inside a request (decision.by.role, history[].performedBy.role).
 * The user roles plus SYSTEM, used for automatic actions such as an SLA escalation.
 * Kept separate from Role so that no user can ever be given the SYSTEM role.
 */
public enum ActorRole {
    ADMIN,
    REVIEWER,
    USER,
    SYSTEM;

    /** The actor role of a real user: same name as the user's Role. */
    public static ActorRole from(Role role) {
        return ActorRole.valueOf(role.name());
    }
}
