package com.example.approval.service;

import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.request.CreateRequestDto;
import com.example.approval.dto.request.RequestDecisionDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.dto.request.RequestSearchDto;
import com.example.approval.dto.request.UpdateRequestDto;
import com.example.approval.exception.BadRequestException;
import com.example.approval.exception.ForbiddenException;
import com.example.approval.exception.ResourceNotFoundException;
import com.example.approval.mapper.DtoMapper;
import com.example.approval.model.ApprovalRequest;
import com.example.approval.model.User;
import com.example.approval.model.enums.ActorRole;
import com.example.approval.model.enums.DecisionOutcome;
import com.example.approval.model.enums.HistoryAction;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.model.enums.Role;
import com.example.approval.repository.RequestRepository;
import com.example.approval.repository.UserRepository;
import com.example.approval.security.UserPrincipal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/**
 * All workflow rules live here. Controllers only pass HTTP input in.
 * Lifecycle: DRAFT -> PENDING -> (ESCALATED) -> APPROVED / REJECTED -> CLOSED -> archived
 */
@Service
public class RequestService {

    private static final Duration SLA = Duration.ofDays(3);

    private final RequestRepository requests;
    private final UserRepository users;
    private final RequestNumberService requestNumbers;

    public RequestService(RequestRepository requests, UserRepository users, RequestNumberService requestNumbers) {
        this.requests = requests;
        this.users = users;
        this.requestNumbers = requestNumbers;
    }

    // ---------------------------------------------------------------- create / update / read

    public RequestResponseDto create(CreateRequestDto dto, UserPrincipal principal) {
        User user = activeUser(principal.getId());
        Instant now = Instant.now();

        ApprovalRequest r = new ApprovalRequest();
        r.setRequestNo(requestNumbers.next());
        r.setTitle(dto.title());
        r.setDescription(dto.description());
        r.setCategory(dto.category());
        r.setPriority(dto.priority());
        r.setStatus(RequestStatus.DRAFT);
        r.setCreatedBy(new ApprovalRequest.UserSnapshot(user.getId(), user.getName()));
        r.setHistory(new ArrayList<>());
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        addHistory(r, HistoryAction.CREATED, null, user, null);
        return DtoMapper.request(requests.save(r));
    }

    public RequestResponseDto update(String id, UpdateRequestDto dto, UserPrincipal principal) {
        User user = activeUser(principal.getId());
        ApprovalRequest r = find(id);
        requireCreator(r, user, "Only the creator can update this request");
        requireStatus(r, "Only DRAFT requests can be updated", RequestStatus.DRAFT);

        r.setTitle(dto.title());
        r.setDescription(dto.description());
        r.setCategory(dto.category());
        r.setPriority(dto.priority());
        touch(r);
        return DtoMapper.request(requests.save(r));
    }

    public RequestResponseDto getDto(String id, UserPrincipal principal) {
        User user = activeUser(principal.getId());
        ApprovalRequest r = find(id);
        if (user.getRole() == Role.USER && !isCreator(r, user)) {
            throw new ForbiddenException("Cannot view another user's request");
        }
        return DtoMapper.request(r);
    }

    // ---------------------------------------------------------------- lifecycle actions

    public RequestResponseDto submit(String id, UserPrincipal principal) {
        User user = activeUser(principal.getId());
        ApprovalRequest r = find(id);
        requireCreator(r, user, "Only the creator can submit");
        requireStatus(r, "Only DRAFT requests can be submitted", RequestStatus.DRAFT);

        Instant now = Instant.now();
        RequestStatus old = r.getStatus();
        r.setStatus(RequestStatus.PENDING);
        r.setSubmittedAt(now);
        r.setSla(new ApprovalRequest.SlaInfo(now.plus(SLA), false, null));
        addHistory(r, HistoryAction.SUBMITTED, old, user, null);
        return DtoMapper.request(requests.save(r));
    }

    public RequestResponseDto assign(String id, String reviewerId, UserPrincipal principal) {
        User admin = activeUser(principal.getId());
        requireRole(admin, Role.ADMIN);
        User reviewer = activeUser(reviewerId);
        if (reviewer.getRole() != Role.REVIEWER) {
            throw new BadRequestException("Assignee must have REVIEWER role");
        }
        ApprovalRequest r = find(id);
        r.setAssignedReviewer(new ApprovalRequest.UserSnapshot(reviewer.getId(), reviewer.getName()));
        addHistory(r, HistoryAction.ASSIGNED, r.getStatus(), admin, "Assigned to " + reviewer.getName());
        return DtoMapper.request(requests.save(r));
    }

    /** approve = true -> APPROVED, approve = false -> REJECTED. */
    public RequestResponseDto decide(String id, RequestDecisionDto dto, UserPrincipal principal, boolean approve) {
        User user = activeUser(principal.getId());
        requireRole(user, Role.ADMIN, Role.REVIEWER);
        ApprovalRequest r = find(id);
        requireStatus(r, "Only PENDING or ESCALATED requests can be decided",
                RequestStatus.PENDING, RequestStatus.ESCALATED);
        requireAssignedReviewerOrAdmin(r, user);

        DecisionOutcome outcome = approve ? DecisionOutcome.APPROVED : DecisionOutcome.REJECTED;
        String reason = dto == null ? null : dto.reason();
        RequestStatus old = r.getStatus();
        r.setStatus(approve ? RequestStatus.APPROVED : RequestStatus.REJECTED);
        r.setDecision(new ApprovalRequest.Decision(outcome, actor(user), reason, Instant.now()));
        addHistory(r, approve ? HistoryAction.APPROVED : HistoryAction.REJECTED, old, user, reason);
        return DtoMapper.request(requests.save(r));
    }

    public RequestResponseDto escalate(String id, UserPrincipal principal) {
        User user = activeUser(principal.getId());
        requireRole(user, Role.ADMIN, Role.REVIEWER);
        ApprovalRequest r = find(id);
        requireStatus(r, "Only PENDING requests can be escalated", RequestStatus.PENDING);
        requireAssignedReviewerOrAdmin(r, user);
        if (r.getSla() == null || r.getSla().getDueAt() == null || r.getSla().getDueAt().isAfter(Instant.now())) {
            throw new BadRequestException("SLA deadline has not passed");
        }

        Instant now = Instant.now();
        RequestStatus old = r.getStatus();
        r.setStatus(RequestStatus.ESCALATED);
        r.setEscalatedAt(now);
        r.getSla().setBreached(true);
        r.getSla().setBreachedAt(now);
        addHistory(r, HistoryAction.ESCALATED, old, user, "SLA breached");
        return DtoMapper.request(requests.save(r));
    }

    public RequestResponseDto close(String id, UserPrincipal principal) {
        User admin = activeUser(principal.getId());
        requireRole(admin, Role.ADMIN);
        ApprovalRequest r = find(id);
        requireStatus(r, "Only APPROVED or REJECTED requests can be closed",
                RequestStatus.APPROVED, RequestStatus.REJECTED);

        RequestStatus old = r.getStatus();
        r.setStatus(RequestStatus.CLOSED);
        r.setClosedAt(Instant.now());
        addHistory(r, HistoryAction.CLOSED, old, admin, null);
        return DtoMapper.request(requests.save(r));
    }

    public RequestResponseDto archive(String id, UserPrincipal principal) {
        User admin = activeUser(principal.getId());
        requireRole(admin, Role.ADMIN);
        ApprovalRequest r = find(id);
        requireStatus(r, "Only CLOSED requests can be archived", RequestStatus.CLOSED);
        if (Boolean.TRUE.equals(r.getArchived())) {
            throw new BadRequestException("Request is already archived");
        }

        r.setArchived(true);
        r.setArchivedAt(Instant.now());
        addHistory(r, HistoryAction.ARCHIVED, r.getStatus(), admin, null);
        return DtoMapper.request(requests.save(r));
    }

    /** Soft delete: the document stays in MongoDB with deleted = true. */
    public void softDelete(String id, UserPrincipal principal) {
        User user = activeUser(principal.getId());
        ApprovalRequest r = find(id);
        requireStatus(r, "Only DRAFT requests can be deleted", RequestStatus.DRAFT);
        if (user.getRole() != Role.ADMIN && !isCreator(r, user)) {
            throw new ForbiddenException("Only the creator or an admin may delete this DRAFT request");
        }

        r.setDeleted(true);
        r.setDeletedAt(Instant.now());
        addHistory(r, HistoryAction.DELETED, r.getStatus(), user, "Soft deleted");
        requests.save(r);
    }

    // ---------------------------------------------------------------- list / search

    public PageResponseDto<RequestResponseDto> search(RequestSearchDto f, UserPrincipal principal) {
        User user = activeUser(principal.getId());

        Stream<ApprovalRequest> stream = requests.findAll().stream()
                .filter(r -> !Boolean.TRUE.equals(r.getDeleted()));

        // A USER only ever sees their own requests.
        if (user.getRole() == Role.USER) {
            stream = stream.filter(r -> isCreator(r, user));
        } else if (f.createdByUserId() != null) {
            stream = stream.filter(r -> r.getCreatedBy() != null
                    && f.createdByUserId().equals(r.getCreatedBy().getUserId()));
        }
        if (f.status() != null) {
            stream = stream.filter(r -> r.getStatus() == f.status());
        }
        if (f.priority() != null) {
            stream = stream.filter(r -> r.getPriority() == f.priority());
        }
        if (f.category() != null) {
            stream = stream.filter(r -> r.getCategory() == f.category());
        }
        if (f.assignedReviewerId() != null) {
            stream = stream.filter(r -> r.getAssignedReviewer() != null
                    && f.assignedReviewerId().equals(r.getAssignedReviewer().getUserId()));
        }

        return toPage(stream, f.page(), f.size());
    }

    public PageResponseDto<RequestResponseDto> byUser(String targetUserId, UserPrincipal principal,
                                                      Integer page, Integer size) {
        User caller = activeUser(principal.getId());
        if (caller.getRole() == Role.USER && !caller.getId().equals(targetUserId)) {
            throw new ForbiddenException("Cannot view another user's requests");
        }

        Stream<ApprovalRequest> stream = requests.findAll().stream()
                .filter(r -> !Boolean.TRUE.equals(r.getDeleted()))
                .filter(r -> r.getCreatedBy() != null && targetUserId.equals(r.getCreatedBy().getUserId()));

        return toPage(stream, page, size);
    }

    // ---------------------------------------------------------------- helpers

    /** Sorts newest first and pages in memory (fine for teaching; use MongoTemplate queries for big data). */
    private PageResponseDto<RequestResponseDto> toPage(Stream<ApprovalRequest> stream, Integer page, Integer size) {
        int p = page == null ? 0 : Math.max(0, page);
        int n = size == null ? 20 : Math.min(100, Math.max(1, size));

        List<ApprovalRequest> all = stream
                .sorted(Comparator.comparing(ApprovalRequest::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        int from = Math.min(p * n, all.size());
        int to = Math.min(from + n, all.size());
        List<RequestResponseDto> content = all.subList(from, to).stream().map(DtoMapper::request).toList();
        int totalPages = (int) Math.ceil((double) all.size() / n);
        return new PageResponseDto<>(content, p, n, all.size(), totalPages, p >= Math.max(0, totalPages - 1));
    }

    private User activeUser(String id) {
        User user = users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ForbiddenException("User is inactive");
        }
        return user;
    }

    private ApprovalRequest find(String id) {
        ApprovalRequest r = requests.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        if (Boolean.TRUE.equals(r.getDeleted())) {
            throw new ResourceNotFoundException("Request not found");
        }
        return r;
    }

    private boolean isCreator(ApprovalRequest r, User user) {
        return r.getCreatedBy() != null && user.getId().equals(r.getCreatedBy().getUserId());
    }

    private void requireCreator(ApprovalRequest r, User user, String message) {
        if (!isCreator(r, user)) {
            throw new ForbiddenException(message);
        }
    }

    private void requireRole(User user, Role... allowed) {
        for (Role role : allowed) {
            if (user.getRole() == role) {
                return;
            }
        }
        throw new ForbiddenException(allowed.length == 1
                ? allowed[0].name() + " role required"
                : "Reviewer or admin role required");
    }

    private void requireStatus(ApprovalRequest r, String message, RequestStatus... allowed) {
        for (RequestStatus status : allowed) {
            if (r.getStatus() == status) {
                return;
            }
        }
        throw new BadRequestException(message);
    }

    /** If a reviewer is assigned, only that reviewer (or an ADMIN) may act on the request. */
    private void requireAssignedReviewerOrAdmin(ApprovalRequest r, User user) {
        if (r.getAssignedReviewer() != null
                && user.getRole() != Role.ADMIN
                && !user.getId().equals(r.getAssignedReviewer().getUserId())) {
            throw new ForbiddenException("Request is assigned to another reviewer");
        }
    }

    private ApprovalRequest.DecisionActor actor(User user) {
        return new ApprovalRequest.DecisionActor(user.getId(), user.getName(), ActorRole.from(user.getRole()));
    }

    private void addHistory(ApprovalRequest r, HistoryAction action, RequestStatus from, User user, String remarks) {
        if (r.getHistory() == null) {
            r.setHistory(new ArrayList<>());
        }
        r.getHistory().add(new ApprovalRequest.HistoryEntry(
                action, from, r.getStatus(), actor(user), remarks, Instant.now()));
        touch(r);
    }

    private void touch(ApprovalRequest r) {
        r.setUpdatedAt(Instant.now());
        r.setVersion(Objects.requireNonNullElse(r.getVersion(), 0L) + 1);
    }
}
