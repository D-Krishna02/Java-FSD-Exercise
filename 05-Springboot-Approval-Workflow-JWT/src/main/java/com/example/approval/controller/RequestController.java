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
import com.example.approval.security.UserPrincipal;
import com.example.approval.service.RequestService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/requests")
@SecurityRequirement(name = "csrfToken")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RequestResponseDto>> create(@Valid @RequestBody CreateRequestDto dto,
                                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", requestService.create(dto, principal)));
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
            @AuthenticationPrincipal UserPrincipal principal) {
        RequestSearchDto filter = new RequestSearchDto(
                status, priority, category, createdByUserId, assignedReviewerId, page, size);
        return ApiResponse.success("Requests fetched", requestService.search(filter, principal));
    }

    @GetMapping("/by-user/{userId}")
    public ApiResponse<PageResponseDto<RequestResponseDto>> byUser(@PathVariable String userId,
                                                                  @RequestParam(defaultValue = "0") Integer page,
                                                                  @RequestParam(defaultValue = "20") Integer size,
                                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("User requests fetched", requestService.byUser(userId, principal, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<RequestResponseDto> get(@PathVariable String id,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request fetched", requestService.getDto(id, principal));
    }

    @PutMapping("/{id}")
    public ApiResponse<RequestResponseDto> update(@PathVariable String id,
                                                  @Valid @RequestBody UpdateRequestDto dto,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request updated", requestService.update(id, dto, principal));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<RequestResponseDto> submit(@PathVariable String id,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request submitted", requestService.submit(id, principal));
    }

    @PatchMapping("/{id}/assign/{reviewerId}")
    public ApiResponse<RequestResponseDto> assign(@PathVariable String id,
                                                  @PathVariable String reviewerId,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Reviewer assigned", requestService.assign(id, reviewerId, principal));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<RequestResponseDto> approve(@PathVariable String id,
                                                   @Valid @RequestBody(required = false) RequestDecisionDto dto,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request approved", requestService.decide(id, dto, principal, true));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<RequestResponseDto> reject(@PathVariable String id,
                                                  @Valid @RequestBody(required = false) RequestDecisionDto dto,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request rejected", requestService.decide(id, dto, principal, false));
    }

    @PostMapping("/{id}/escalate")
    public ApiResponse<RequestResponseDto> escalate(@PathVariable String id,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request escalated", requestService.escalate(id, principal));
    }

    @PostMapping("/{id}/close")
    public ApiResponse<RequestResponseDto> close(@PathVariable String id,
                                                 @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request closed", requestService.close(id, principal));
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<RequestResponseDto> archive(@PathVariable String id,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request archived", requestService.archive(id, principal));
    }

    /** Soft delete (DRAFT only). */
    @DeleteMapping("/{id}")
    public ApiResponse<String> delete(@PathVariable String id,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        requestService.softDelete(id, principal);
        return ApiResponse.success("Request soft-deleted", id);
    }
}
