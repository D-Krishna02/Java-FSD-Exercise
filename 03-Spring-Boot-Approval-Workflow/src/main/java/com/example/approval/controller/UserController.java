package com.example.approval.controller;

import com.example.approval.dto.common.ApiResponse;
import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.user.CreateUserRequestDto;
import com.example.approval.dto.user.UpdateUserRequestDto;
import com.example.approval.dto.user.UpdateUserStatusDto;
import com.example.approval.dto.user.UserResponseDto;
import com.example.approval.mapper.DtoMapper;
import com.example.approval.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Plain user CRUD. Open to every caller because this project has no login. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<UserResponseDto>> create(@Valid @RequestBody CreateUserRequestDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User created", userService.create(dto)));
    }

    @GetMapping
    public ApiResponse<PageResponseDto<UserResponseDto>> list(@RequestParam(defaultValue = "0") Integer page,
                                                             @RequestParam(defaultValue = "20") Integer size) {
        return ApiResponse.success("Users fetched", userService.list(page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserResponseDto> get(@PathVariable String id) {
        return ApiResponse.success("User fetched", DtoMapper.user(userService.get(id)));
    }

    @PutMapping("/{id}")
    public ApiResponse<UserResponseDto> update(@PathVariable String id,
                                               @Valid @RequestBody UpdateUserRequestDto dto) {
        return ApiResponse.success("User updated", userService.update(id, dto));
    }

    @PatchMapping("/{id}/active")
    public ApiResponse<UserResponseDto> setActive(@PathVariable String id,
                                                  @Valid @RequestBody UpdateUserStatusDto dto) {
        return ApiResponse.success("User status updated", userService.active(id, dto));
    }
}
