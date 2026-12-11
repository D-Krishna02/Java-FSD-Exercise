package com.example.approval.model;

import com.example.approval.model.enums.ActorRole;
import com.example.approval.model.enums.DecisionOutcome;
import com.example.approval.model.enums.HistoryAction;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Maps to the "requests" collection.
 * The static nested classes below are EMBEDDED inside each request document;
 * they are not separate collections, so they have no @Document annotation.
 */
@Data
@NoArgsConstructor
@Document(collection = "requests")
public class ApprovalRequest {

    @Id
    private String id;

    @Indexed(unique = true)
    private String requestNo;

    private String title;
    private String description;
    private RequestCategory category;
    private RequestPriority priority;
    private RequestStatus status;

    private UserSnapshot createdBy;
    private UserSnapshot assignedReviewer;
    private Instant submittedAt;
    private SlaInfo sla;
    private Instant escalatedAt;
    private Decision decision;
    private Instant closedAt;

    private Boolean archived = false;
    private Instant archivedAt;
    private Boolean deleted = false;
    private Instant deletedAt;

    private List<HistoryEntry> history = new ArrayList<>();

    private Instant createdAt;
    private Instant updatedAt;
    private Long version = 0L;

    /** { userId: ObjectId, name } - copy of the user at the time of the action. */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserSnapshot {
        // Stored as ObjectId (same as the sample data), exposed as String in Java.
        @Field(targetType = FieldType.OBJECT_ID)
        private String userId;
        private String name;
    }

    /** { dueAt, breached, breachedAt } */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SlaInfo {
        private Instant dueAt;
        private Boolean breached = false;
        private Instant breachedAt;
    }

    /** { outcome, by, reason, at } */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Decision {
        private DecisionOutcome outcome;
        private DecisionActor by;
        private String reason;
        private Instant at;
    }

    /** { userId: ObjectId, name, role } */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DecisionActor {
        @Field(targetType = FieldType.OBJECT_ID)
        private String userId;
        private String name;
        private ActorRole role;
    }

    /** One entry of the history array. */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoryEntry {
        private HistoryAction action;
        private RequestStatus fromStatus;
        private RequestStatus toStatus;
        private DecisionActor performedBy;
        private String remarks;
        private Instant at;
    }
}
