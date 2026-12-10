package com.example.approvalflow.dto;

import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.model.ApprovalRequest.Decision;
import com.example.approvalflow.model.ApprovalRequest.HistoryEntry;
import com.example.approvalflow.model.ApprovalRequest.SlaInfo;
import com.example.approvalflow.model.ApprovalRequest.UserSnapshot;

import java.time.Instant;
import java.util.List;

public record RequestResponseDto(
        String id,
        String requestNo,
        String title,
        String description,
        RequestCategory category,
        RequestPriority priority,
        RequestStatus status,
        UserSnapshot createdBy,
        UserSnapshot assignedReviewer,
        Instant submittedAt,
        SlaInfo sla,
        Instant escalatedAt,
        Decision decision,
        Instant closedAt,
        boolean archived,
        Instant archivedAt,
        boolean deleted,
        Instant deletedAt,
        List<HistoryEntry> history,
        Instant createdAt,
        Instant updatedAt,
        int version
) {
}
