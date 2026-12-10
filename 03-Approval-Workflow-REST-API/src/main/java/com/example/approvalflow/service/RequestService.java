package com.example.approvalflow.service;

import com.example.approvalflow.common.PageResponse;
import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.RequestActionDto;
import com.example.approvalflow.dto.RequestDecisionDto;
import com.example.approvalflow.dto.RequestResponseDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ForbiddenOperationException;
import com.example.approvalflow.exception.InvalidStatusTransitionException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.model.ApprovalRequest.Decision;
import com.example.approvalflow.model.ApprovalRequest.DecisionActor;
import com.example.approvalflow.model.ApprovalRequest.HistoryEntry;
import com.example.approvalflow.model.ApprovalRequest.SlaInfo;
import com.example.approvalflow.model.ApprovalRequest.UserSnapshot;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class RequestService {

    private static final int MAX_REQUEST_NO_ATTEMPTS = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<RequestStatus> DECIDABLE_STATUSES =
            EnumSet.of(RequestStatus.PENDING, RequestStatus.ESCALATED);
    private static final Set<RequestStatus> CLOSABLE_STATUSES =
            EnumSet.of(RequestStatus.APPROVED, RequestStatus.REJECTED);
    private static final Set<Role> REVIEWER_ROLES = EnumSet.of(Role.REVIEWER, Role.ADMIN);

    private final RequestRepository requestRepository;
    private final UserService userService;
    private final RequestNumberService requestNumberService;
    private final MongoTemplate mongoTemplate;
    private final Duration slaDuration;

    public RequestService(RequestRepository requestRepository,
                          UserService userService,
                          RequestNumberService requestNumberService,
                          MongoTemplate mongoTemplate,
                          @Value("${approval.sla.hours:48}") long slaHours) {
        this.requestRepository = requestRepository;
        this.userService = userService;
        this.requestNumberService = requestNumberService;
        this.mongoTemplate = mongoTemplate;
        this.slaDuration = Duration.ofHours(slaHours);
    }

    // ------------------------------------------------------------------ queries

    /** Paginated list with optional filters. Soft-deleted requests are always excluded. */
    public PageResponse<RequestResponseDto> list(RequestStatus status, RequestCategory category,
                                                 RequestPriority priority, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }

        Criteria criteria = Criteria.where("deleted").is(false);
        if (status != null) {
            criteria = criteria.and("status").is(status);
        }
        if (category != null) {
            criteria = criteria.and("category").is(category);
        }
        if (priority != null) {
            criteria = criteria.and("priority").is(priority);
        }

        Query query = new Query(criteria);
        long total = mongoTemplate.count(query, ApprovalRequest.class);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<RequestResponseDto> content = mongoTemplate.find(query.with(pageable), ApprovalRequest.class)
                .stream().map(RequestService::toDto).toList();

        int totalPages = (int) Math.ceil((double) total / size);
        return new PageResponse<>(content, page, size, total, totalPages);
    }

    public ApprovalRequest findById(String id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found: " + id));
    }

    /** All non-deleted requests created by a user. */
    public List<ApprovalRequest> findByUser(String userId) {
        userService.findById(userId); // 404 if the user does not exist
        return requestRepository.findByCreatedByUserIdAndDeletedFalse(userId);
    }

    // ------------------------------------------------------------------ workflow

    /** Create: validate creator, assign unique requestNo, set DRAFT, add CREATED history. */
    public ApprovalRequest create(CreateRequestDto dto) {
        User creator = userService.findActiveUser(dto.createdByUserId(), "Creator");
        Instant now = Instant.now();

        ApprovalRequest request = new ApprovalRequest();
        request.setTitle(dto.title().trim());
        request.setDescription(dto.description().trim());
        request.setCategory(dto.category());
        request.setPriority(dto.priority());
        request.setStatus(RequestStatus.DRAFT);
        request.setCreatedBy(new UserSnapshot(creator.getId(), creator.getName()));
        request.setArchived(false);
        request.setDeleted(false);
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(0);
        request.getHistory().add(new HistoryEntry(
                "CREATED", null, RequestStatus.DRAFT, actor(creator), "Request created", now));

        // requestNo is protected by a unique index; retry if another request took the same number.
        for (int attempt = 1; ; attempt++) {
            request.setRequestNo(requestNumberService.next());
            try {
                return requestRepository.insert(request);
            } catch (DuplicateKeyException ex) {
                if (attempt >= MAX_REQUEST_NO_ATTEMPTS) {
                    throw ex;
                }
                pauseBeforeRetry();
            }
        }
    }

    /** Submit: DRAFT -> PENDING, set submittedAt, assigned reviewer and SLA. */
    public ApprovalRequest submit(String id, SubmitRequestDto dto) {
        ApprovalRequest request = findActiveRequest(id);
        requireStatus(request, EnumSet.of(RequestStatus.DRAFT), "submitted");

        User creator = userService.findActiveUser(request.getCreatedBy().getUserId(), "Creator");
        User reviewer = userService.findActiveUser(dto.reviewerUserId(), "Reviewer");
        if (!REVIEWER_ROLES.contains(reviewer.getRole())) {
            throw new BadRequestException("Assigned reviewer must have role REVIEWER or ADMIN");
        }

        Instant now = Instant.now();
        request.setStatus(RequestStatus.PENDING);
        request.setSubmittedAt(now);
        request.setAssignedReviewer(new UserSnapshot(reviewer.getId(), reviewer.getName()));
        request.setSla(new SlaInfo(now.plus(slaDuration), false, null));
        addHistory(request, "SUBMITTED", RequestStatus.DRAFT, RequestStatus.PENDING, actor(creator),
                "Submitted for review to " + reviewer.getName(), now);

        ApprovalRequest saved = save(request, now);
        userService.refreshActiveRequestCount(creator.getId());
        return saved;
    }

    /** Approve: reviewer/admin only; allowed from PENDING or ESCALATED. */
    public ApprovalRequest approve(String id, RequestDecisionDto dto) {
        return decide(id, dto, RequestStatus.APPROVED);
    }

    /** Reject: reviewer/admin only; allowed from PENDING or ESCALATED; a reason is required. */
    public ApprovalRequest reject(String id, RequestDecisionDto dto) {
        if (dto.reason() == null || dto.reason().isBlank()) {
            throw new BadRequestException("A reason is required to reject a request");
        }
        return decide(id, dto, RequestStatus.REJECTED);
    }

    private ApprovalRequest decide(String id, RequestDecisionDto dto, RequestStatus outcome) {
        ApprovalRequest request = findActiveRequest(id);
        User reviewer = userService.findActiveUser(dto.reviewerUserId(), "Reviewer");
        if (!REVIEWER_ROLES.contains(reviewer.getRole())) {
            throw new ForbiddenOperationException(
                    "Only users with role REVIEWER or ADMIN can " + verb(outcome) + " requests");
        }
        requireStatus(request, DECIDABLE_STATUSES, verb(outcome) + "d");

        Instant now = Instant.now();
        RequestStatus from = request.getStatus();
        String reason = dto.reason() == null || dto.reason().isBlank() ? null : dto.reason().trim();
        DecisionActor by = actor(reviewer);

        request.setStatus(outcome);
        request.setDecision(new Decision(outcome.name(), by, reason, now));
        addHistory(request, outcome.name(), from, outcome, by, reason, now);

        ApprovalRequest saved = save(request, now);
        userService.refreshActiveRequestCount(request.getCreatedBy().getUserId());
        return saved;
    }

    /** Escalate: PENDING -> ESCALATED, only once the SLA due time has passed. */
    public ApprovalRequest escalate(String id) {
        ApprovalRequest request = findActiveRequest(id);
        requireStatus(request, EnumSet.of(RequestStatus.PENDING), "escalated");

        Instant now = Instant.now();
        SlaInfo sla = request.getSla();
        if (sla == null || sla.getDueAt() == null || !now.isAfter(sla.getDueAt())) {
            throw new BadRequestException("Request can only be escalated after its SLA due time has passed");
        }

        sla.setBreached(true);
        sla.setBreachedAt(now);
        request.setStatus(RequestStatus.ESCALATED);
        request.setEscalatedAt(now);
        addHistory(request, "ESCALATED", RequestStatus.PENDING, RequestStatus.ESCALATED, null,
                "SLA breached; due at " + sla.getDueAt(), now);
        return save(request, now);
    }

    /** Close: APPROVED/REJECTED -> CLOSED. */
    public ApprovalRequest close(String id, RequestActionDto dto) {
        ApprovalRequest request = findActiveRequest(id);
        requireStatus(request, CLOSABLE_STATUSES, "closed");
        User user = userService.findActiveUser(dto.userId(), "User");

        Instant now = Instant.now();
        RequestStatus from = request.getStatus();
        request.setStatus(RequestStatus.CLOSED);
        request.setClosedAt(now);
        addHistory(request, "CLOSED", from, RequestStatus.CLOSED, actor(user), dto.remarks(), now);
        return save(request, now);
    }

    /** Archive: only CLOSED requests; sets the archived flag (status stays CLOSED). */
    public ApprovalRequest archive(String id, RequestActionDto dto) {
        ApprovalRequest request = findActiveRequest(id);
        requireStatus(request, EnumSet.of(RequestStatus.CLOSED), "archived");
        if (request.isArchived()) {
            throw new InvalidStatusTransitionException("Request is already archived");
        }
        User user = userService.findActiveUser(dto.userId(), "User");

        Instant now = Instant.now();
        request.setArchived(true);
        request.setArchivedAt(now);
        addHistory(request, "ARCHIVED", RequestStatus.CLOSED, RequestStatus.CLOSED, actor(user), dto.remarks(), now);
        return save(request, now);
    }

    /** Delete: soft delete only (deleted flag + deletedAt); the document is never physically removed. */
    public ApprovalRequest softDelete(String id, RequestActionDto dto) {
        ApprovalRequest request = findActiveRequest(id);
        User user = userService.findActiveUser(dto.userId(), "User");

        Instant now = Instant.now();
        request.setDeleted(true);
        request.setDeletedAt(now);
        addHistory(request, "DELETED", request.getStatus(), request.getStatus(), actor(user), dto.remarks(), now);

        ApprovalRequest saved = save(request, now);
        userService.refreshActiveRequestCount(request.getCreatedBy().getUserId());
        return saved;
    }

    // ------------------------------------------------------------------ helpers

    /** Loads a request for a workflow action; soft-deleted requests cannot be acted on. */
    private ApprovalRequest findActiveRequest(String id) {
        ApprovalRequest request = findById(id);
        if (request.isDeleted()) {
            throw new BadRequestException("Request has been deleted");
        }
        return request;
    }

    private static void requireStatus(ApprovalRequest request, Set<RequestStatus> allowed, String action) {
        if (!allowed.contains(request.getStatus())) {
            throw new InvalidStatusTransitionException(
                    "Request " + request.getRequestNo() + " is " + request.getStatus()
                            + " and cannot be " + action + " (allowed from: " + allowed + ")");
        }
    }

    private static void addHistory(ApprovalRequest request, String action, RequestStatus from,
                                   RequestStatus to, DecisionActor by, String remarks, Instant at) {
        if (request.getHistory() == null) {
            request.setHistory(new ArrayList<>());
        }
        request.getHistory().add(new HistoryEntry(action, from, to, by, remarks, at));
    }

    private ApprovalRequest save(ApprovalRequest request, Instant now) {
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        return requestRepository.save(request);
    }

    /** Short random pause so requests that collided on the same requestNo don't collide again. */
    private static void pauseBeforeRetry() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(5, 50));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static DecisionActor actor(User user) {
        return new DecisionActor(user.getId(), user.getName(), user.getRole().name());
    }

    private static String verb(RequestStatus outcome) {
        return outcome == RequestStatus.APPROVED ? "approve" : "reject";
    }

    public static RequestResponseDto toDto(ApprovalRequest r) {
        return new RequestResponseDto(
                r.getId(), r.getRequestNo(), r.getTitle(), r.getDescription(),
                r.getCategory(), r.getPriority(), r.getStatus(),
                r.getCreatedBy(), r.getAssignedReviewer(), r.getSubmittedAt(), r.getSla(),
                r.getEscalatedAt(), r.getDecision(), r.getClosedAt(),
                r.isArchived(), r.getArchivedAt(), r.isDeleted(), r.getDeletedAt(),
                r.getHistory() == null ? List.of() : r.getHistory(),
                r.getCreatedAt(), r.getUpdatedAt(), r.getVersion());
    }
}
