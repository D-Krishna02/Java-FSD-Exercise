package com.example.approval.controller;

import com.example.approval.dto.common.ApiResponse;
import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.user.UpdateUserRequestDto;
import com.example.approval.dto.user.UpdateUserStatusDto;
import com.example.approval.dto.user.UserResponseDto;
import com.example.approval.mapper.DtoMapper;
import com.example.approval.security.UserPrincipal;
import com.example.approval.service.UserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@SecurityRequirement(name = "csrfToken")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** Any logged-in user: returns their own profile. */
    @GetMapping("/me")
    public ApiResponse<UserResponseDto> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Current user", DtoMapper.user(userService.get(principal.getId())));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PageResponseDto<UserResponseDto>> list(@RequestParam(defaultValue = "0") Integer page,
                                                             @RequestParam(defaultValue = "20") Integer size) {
        return ApiResponse.success("Users fetched", userService.list(page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserResponseDto> get(@PathVariable String id) {
        return ApiResponse.success("User fetched", DtoMapper.user(userService.get(id)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserResponseDto> update(@PathVariable String id,
                                               @Valid @RequestBody UpdateUserRequestDto dto) {
        return ApiResponse.success("User updated", userService.update(id, dto));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserResponseDto> setActive(@PathVariable String id,
                                                  @Valid @RequestBody UpdateUserStatusDto dto) {
        return ApiResponse.success("User status updated", userService.active(id, dto));
    }
}
