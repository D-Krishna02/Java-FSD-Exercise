package com.example.approval.dto.request;

import com.example.approval.model.enums.DecisionOutcome;
import java.time.Instant;

public record DecisionResponseDto(
        DecisionOutcome outcome,
        RequestActorDto by,
        String reason,
        Instant at) {
}
