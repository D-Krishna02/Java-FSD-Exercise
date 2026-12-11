package com.example.approval.controller;

import com.example.approval.dto.common.ApiResponse;
import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.request.CreateRequestDto;
import com.example.approval.dto.request.RequestDecisionDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.dto.request.RequestSearchDto;
import com.example.approval.dto.request.UpdateRequestDto;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.service.RequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * No login in this project. Every endpoint reads the acting user's id from the
 * X-User-Id header. This is NOT security - anyone can send any id - it only tells
 * RequestService whose role and ownership rules to apply.
 */
@RestController
@RequestMapping("/api/requests")
public class RequestController {

    public static final String USER_HEADER = "X-User-Id";

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RequestResponseDto>> create(@Valid @RequestBody CreateRequestDto dto,
                                                                  @RequestHeader(USER_HEADER) String actingUserId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", requestService.create(dto, actingUserId)));
    }

    @GetMapping
    public ApiResponse<PageResponseDto<RequestResponseDto>> search(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) RequestPriority priority,
            @RequestParam(required = false) RequestCategory category,
            @RequestParam(required = false) String createdByUserId,
            @RequestParam(required = false) String assignedReviewerId,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestHeader(USER_HEADER) String actingUserId) {
        RequestSearchDto filter = new RequestSearchDto(
                status, priority, category, createdByUserId, assignedReviewerId, page, size);
        return ApiResponse.success("Requests fetched", requestService.search(filter, actingUserId));
    }

    @GetMapping("/by-user/{userId}")
    public ApiResponse<PageResponseDto<RequestResponseDto>> byUser(@PathVariable String userId,
                                                                  @RequestParam(defaultValue = "0") Integer page,
                                                                  @RequestParam(defaultValue = "20") Integer size,
                                                                  @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("User requests fetched", requestService.byUser(userId, actingUserId, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<RequestResponseDto> get(@PathVariable String id,
                                               @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request fetched", requestService.getDto(id, actingUserId));
    }

    @PutMapping("/{id}")
    public ApiResponse<RequestResponseDto> update(@PathVariable String id,
                                                  @Valid @RequestBody UpdateRequestDto dto,
                                                  @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request updated", requestService.update(id, dto, actingUserId));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<RequestResponseDto> submit(@PathVariable String id,
                                                  @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request submitted", requestService.submit(id, actingUserId));
    }

    @PatchMapping("/{id}/assign/{reviewerId}")
    public ApiResponse<RequestResponseDto> assign(@PathVariable String id,
                                                  @PathVariable String reviewerId,
                                                  @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Reviewer assigned", requestService.assign(id, reviewerId, actingUserId));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<RequestResponseDto> approve(@PathVariable String id,
                                                   @Valid @RequestBody(required = false) RequestDecisionDto dto,
                                                   @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request approved", requestService.decide(id, dto, actingUserId, true));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<RequestResponseDto> reject(@PathVariable String id,
                                                  @Valid @RequestBody(required = false) RequestDecisionDto dto,
                                                  @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request rejected", requestService.decide(id, dto, actingUserId, false));
    }

    @PostMapping("/{id}/escalate")
    public ApiResponse<RequestResponseDto> escalate(@PathVariable String id,
                                                    @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request escalated", requestService.escalate(id, actingUserId));
    }

    @PostMapping("/{id}/close")
    public ApiResponse<RequestResponseDto> close(@PathVariable String id,
                                                 @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request closed", requestService.close(id, actingUserId));
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<RequestResponseDto> archive(@PathVariable String id,
                                                   @RequestHeader(USER_HEADER) String actingUserId) {
        return ApiResponse.success("Request archived", requestService.archive(id, actingUserId));
    }

    /** Soft delete (DRAFT only). */
    @DeleteMapping("/{id}")
    public ApiResponse<String> delete(@PathVariable String id,
                                      @RequestHeader(USER_HEADER) String actingUserId) {
        requestService.softDelete(id, actingUserId);
        return ApiResponse.success("Request soft-deleted", id);
    }
}
