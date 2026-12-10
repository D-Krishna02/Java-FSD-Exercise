package com.example.approvalflow.model;

import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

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
    private boolean archived;
    private Instant archivedAt;
    private boolean deleted;
    private Instant deletedAt;
    private List<HistoryEntry> history = new ArrayList<>();
    private Instant createdAt;
    private Instant updatedAt;
    private int version;

    public ApprovalRequest() {
    }

    // ---------- Embedded value types (stored inside the request document) ----------

    public static class UserSnapshot {
        private String userId;
        private String name;

        public UserSnapshot() {
        }

        public UserSnapshot(String userId, String name) {
            this.userId = userId;
            this.name = name;
        }

        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    public static class SlaInfo {
        private Instant dueAt;
        private boolean breached;
        private Instant breachedAt;

        public SlaInfo() {
        }

        public SlaInfo(Instant dueAt, boolean breached, Instant breachedAt) {
            this.dueAt = dueAt;
            this.breached = breached;
            this.breachedAt = breachedAt;
        }

        public Instant getDueAt() { return dueAt; }
        public void setDueAt(Instant dueAt) { this.dueAt = dueAt; }

        public boolean isBreached() { return breached; }
        public void setBreached(boolean breached) { this.breached = breached; }

        public Instant getBreachedAt() { return breachedAt; }
        public void setBreachedAt(Instant breachedAt) { this.breachedAt = breachedAt; }
    }

    public static class Decision {
        private String outcome;
        private DecisionActor by;
        private String reason;
        private Instant at;

        public Decision() {
        }

        public Decision(String outcome, DecisionActor by, String reason, Instant at) {
            this.outcome = outcome;
            this.by = by;
            this.reason = reason;
            this.at = at;
        }

        public String getOutcome() { return outcome; }
        public void setOutcome(String outcome) { this.outcome = outcome; }

        public DecisionActor getBy() { return by; }
        public void setBy(DecisionActor by) { this.by = by; }

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }

        public Instant getAt() { return at; }
        public void setAt(Instant at) { this.at = at; }
    }

    public static class DecisionActor {
        private String userId;
        private String name;
        private String role;

        public DecisionActor() {
        }

        public DecisionActor(String userId, String name, String role) {
            this.userId = userId;
            this.name = name;
            this.role = role;
        }

        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }

    public static class HistoryEntry {
        private String action;
        private RequestStatus fromStatus;
        private RequestStatus toStatus;
        private DecisionActor performedBy;
        private String remarks;
        private Instant at;

        public HistoryEntry() {
        }

        public HistoryEntry(String action, RequestStatus fromStatus, RequestStatus toStatus,
                            DecisionActor performedBy, String remarks, Instant at) {
            this.action = action;
            this.fromStatus = fromStatus;
            this.toStatus = toStatus;
            this.performedBy = performedBy;
            this.remarks = remarks;
            this.at = at;
        }

        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }

        public RequestStatus getFromStatus() { return fromStatus; }
        public void setFromStatus(RequestStatus fromStatus) { this.fromStatus = fromStatus; }

        public RequestStatus getToStatus() { return toStatus; }
        public void setToStatus(RequestStatus toStatus) { this.toStatus = toStatus; }

        public DecisionActor getPerformedBy() { return performedBy; }
        public void setPerformedBy(DecisionActor performedBy) { this.performedBy = performedBy; }

        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }

        public Instant getAt() { return at; }
        public void setAt(Instant at) { this.at = at; }
    }

    // ---------- Getters and setters ----------

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getRequestNo() { return requestNo; }
    public void setRequestNo(String requestNo) { this.requestNo = requestNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public RequestCategory getCategory() { return category; }
    public void setCategory(RequestCategory category) { this.category = category; }

    public RequestPriority getPriority() { return priority; }
    public void setPriority(RequestPriority priority) { this.priority = priority; }

    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }

    public UserSnapshot getCreatedBy() { return createdBy; }
    public void setCreatedBy(UserSnapshot createdBy) { this.createdBy = createdBy; }

    public UserSnapshot getAssignedReviewer() { return assignedReviewer; }
    public void setAssignedReviewer(UserSnapshot assignedReviewer) { this.assignedReviewer = assignedReviewer; }

    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }

    public SlaInfo getSla() { return sla; }
    public void setSla(SlaInfo sla) { this.sla = sla; }

    public Instant getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(Instant escalatedAt) { this.escalatedAt = escalatedAt; }

    public Decision getDecision() { return decision; }
    public void setDecision(Decision decision) { this.decision = decision; }

    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }

    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }

    public Instant getArchivedAt() { return archivedAt; }
    public void setArchivedAt(Instant archivedAt) { this.archivedAt = archivedAt; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }

    public List<HistoryEntry> getHistory() { return history; }
    public void setHistory(List<HistoryEntry> history) { this.history = history; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
}
