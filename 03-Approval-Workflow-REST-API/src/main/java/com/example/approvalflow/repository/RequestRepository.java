package com.example.approvalflow.repository;

import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.model.ApprovalRequest;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RequestRepository extends MongoRepository<ApprovalRequest, String> {

    Optional<ApprovalRequest> findByRequestNo(String requestNo);

    List<ApprovalRequest> findByCreatedByUserIdAndDeletedFalse(String userId);

    List<ApprovalRequest> findByAssignedReviewerUserIdAndStatusAndDeletedFalse(
            String reviewerId, RequestStatus status);

    boolean existsByRequestNo(String requestNo);

    /** Highest request number with the given prefix (e.g. "REQ-2026-"), used to compute the next one. */
    Optional<ApprovalRequest> findTopByRequestNoStartingWithOrderByRequestNoDesc(String prefix);

    /** Used to keep users.activeRequestCount in step with the user's open requests. */
    long countByCreatedByUserIdAndStatusInAndDeletedFalse(String userId, Collection<RequestStatus> statuses);
}
