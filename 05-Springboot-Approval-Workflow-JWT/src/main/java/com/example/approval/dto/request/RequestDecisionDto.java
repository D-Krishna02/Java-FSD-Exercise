package com.example.approval.dto.request;

import jakarta.validation.constraints.Size;

/** Optional body of POST /api/requests/{id}/approve and /reject. */
public record RequestDecisionDto(@Size(max = 1000) String reason) {
}
