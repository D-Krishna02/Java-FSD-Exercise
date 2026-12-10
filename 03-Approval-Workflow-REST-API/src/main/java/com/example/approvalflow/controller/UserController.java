package com.example.approvalflow.controller;

import com.example.approvalflow.common.ApiResponse;
import com.example.approvalflow.dto.UpdateUserActiveDto;
import com.example.approvalflow.dto.UserResponseDto;
import com.example.approvalflow.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponseDto>>> list() {
        List<UserResponseDto> users = userService.findAll().stream().map(UserService::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Users fetched", users));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponseDto>> get(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("User fetched", UserService.toDto(userService.findById(id))));
    }

    @PatchMapping("/{id}/active")
    public ResponseEntity<ApiResponse<UserResponseDto>> setActive(@PathVariable String id,
                                                                  @Valid @RequestBody UpdateUserActiveDto dto) {
        var user = userService.setActive(id, dto.active());
        String message = user.isActive() ? "User activated" : "User deactivated";
        return ResponseEntity.ok(ApiResponse.success(message, UserService.toDto(user)));
    }
}
