package com.example.approval.dto.request;

import com.example.approval.model.enums.ActorRole;

/** A person shown inside a request response (creator, reviewer, decider, history actor). */
public record RequestActorDto(
        String userId,
        String name,
        ActorRole role) {
}
