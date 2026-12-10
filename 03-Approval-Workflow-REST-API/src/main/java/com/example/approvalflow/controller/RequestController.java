package com.example.approvalflow.controller;

import com.example.approvalflow.common.ApiResponse;
import com.example.approvalflow.common.PageResponse;
import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.RequestActionDto;
import com.example.approvalflow.dto.RequestDecisionDto;
import com.example.approvalflow.dto.RequestResponseDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.service.RequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.approvalflow.service.RequestService.toDto;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RequestResponseDto>> create(@Valid @RequestBody CreateRequestDto dto) {
        var saved = requestService.create(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", toDto(saved)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RequestResponseDto>>> list(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) RequestCategory category,
            @RequestParam(required = false) RequestPriority priority,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        var result = requestService.list(status, category, priority, page, size);
        return ResponseEntity.ok(ApiResponse.success("Requests fetched", result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RequestResponseDto>> get(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("Request fetched", toDto(requestService.findById(id))));
    }

    @GetMapping("/by-user/{userId}")
    public ResponseEntity<ApiResponse<List<RequestResponseDto>>> byUser(@PathVariable String userId) {
        var requests = requestService.findByUser(userId).stream().map(RequestService::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Requests fetched", requests));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<RequestResponseDto>> submit(@PathVariable String id,
                                                                  @Valid @RequestBody SubmitRequestDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request submitted", toDto(requestService.submit(id, dto))));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<RequestResponseDto>> approve(@PathVariable String id,
                                                                   @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request approved", toDto(requestService.approve(id, dto))));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<RequestResponseDto>> reject(@PathVariable String id,
                                                                  @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request rejected", toDto(requestService.reject(id, dto))));
    }

    @PostMapping("/{id}/escalate")
    public ResponseEntity<ApiResponse<RequestResponseDto>> escalate(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("Request escalated", toDto(requestService.escalate(id))));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ApiResponse<RequestResponseDto>> close(@PathVariable String id,
                                                                 @Valid @RequestBody RequestActionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request closed", toDto(requestService.close(id, dto))));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<RequestResponseDto>> archive(@PathVariable String id,
                                                                   @Valid @RequestBody RequestActionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request archived", toDto(requestService.archive(id, dto))));
    }

    /** Soft delete: the document stays in MongoDB with deleted=true. */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RequestResponseDto>> delete(@PathVariable String id,
                                                                  @Valid @RequestBody RequestActionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request deleted", toDto(requestService.softDelete(id, dto))));
    }
}
