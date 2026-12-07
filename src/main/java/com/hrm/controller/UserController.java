package com.hrm.controller;

import com.hrm.dto.ApiResponse;
import com.hrm.dto.PageResponse;
import com.hrm.dto.user.UserRequest;
import com.hrm.dto.user.UserResponse;
import com.hrm.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.hrm.security.UserPrincipal;

import java.util.List;

@RestController
@RequestMapping({"/api/users", "/users"})
@RequiredArgsConstructor
@Validated
@Tag(name = "User Management", description = "User management APIs for Admin / HR")
public class UserController {

    private final UserService userService;

    @GetMapping
    @Operation(summary = "Get all users with pagination, optionally filter by department")
    public ResponseEntity<ApiResponse<?>> getAll(
            @RequestParam(required = false) Long departmentId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            Pageable pageable) {
        if (currentUser != null && "MANAGER".equalsIgnoreCase(currentUser.getSystemRole())) {
            if (currentUser.getDepartmentId() == null) return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", List.of()));
            return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", userService.getByDepartmentId(currentUser.getDepartmentId())));
        }
        if (departmentId != null) {
            List<UserResponse> users = userService.getByDepartmentId(departmentId);
            return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", users));
        }
        Page<UserResponse> page = userService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", new PageResponse<>(page)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID")
    public ResponseEntity<ApiResponse<UserResponse>> getById(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal currentUser) {
        UserResponse response = userService.getById(id);
        if (currentUser != null && "MANAGER".equalsIgnoreCase(currentUser.getSystemRole())
                && (currentUser.getDepartmentId() == null || !currentUser.getDepartmentId().equals(response.getDepartmentId())))
            throw new AccessDeniedException("Chỉ xem được nhân sự cùng phòng ban.");
        return ResponseEntity.ok(ApiResponse.success("User retrieved successfully", response));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    @Operation(summary = "Create a new user / employee")
    public ResponseEntity<ApiResponse<UserResponse>> create(@Valid @RequestBody UserRequest request,
                                                            @AuthenticationPrincipal UserPrincipal currentUser) {
        if (currentUser != null && "MANAGER".equalsIgnoreCase(currentUser.getSystemRole())) {
            request.setSystemRole(null);
        } else {
            rejectNonAdminRoleChange(request, currentUser);
        }
        UserResponse response = userService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User created successfully", response));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    @Operation(summary = "Update user information")
    public ResponseEntity<ApiResponse<UserResponse>> update(@PathVariable Long id,
                                                            @Valid @RequestBody UserRequest request,
                                                            @AuthenticationPrincipal UserPrincipal currentUser) {
        if (currentUser != null && "MANAGER".equalsIgnoreCase(currentUser.getSystemRole())) {
            request.setSystemRole(null);
        } else {
            rejectNonAdminRoleChange(request, currentUser);
        }
        if (currentUser != null && !"ADMIN".equalsIgnoreCase(currentUser.getSystemRole())
                && "ADMIN".equalsIgnoreCase(userService.getById(id).getSystemRole())) {
            throw new AccessDeniedException("Chỉ admin được thay đổi tài khoản Admin.");
        }
        UserResponse response = userService.update(id, request);
        return ResponseEntity.ok(ApiResponse.success("User updated successfully", response));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    @Operation(summary = "Deactivate user")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id,
                                                    @AuthenticationPrincipal UserPrincipal currentUser) {
        if (currentUser != null && !"ADMIN".equalsIgnoreCase(currentUser.getSystemRole())
                && "ADMIN".equalsIgnoreCase(userService.getById(id).getSystemRole())) {
            throw new AccessDeniedException("Chỉ admin được thay đổi tài khoản Admin.");
        }
        userService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("User deactivated successfully", null));
    }

    private void rejectNonAdminRoleChange(UserRequest request, UserPrincipal currentUser) {
        if (currentUser == null || "ADMIN".equalsIgnoreCase(currentUser.getSystemRole())
                || request.getSystemRole() == null) return;
        String requesterRole = currentUser.getSystemRole().toUpperCase(java.util.Locale.ROOT);
        String requestedRole = request.getSystemRole().toUpperCase(java.util.Locale.ROOT);
        boolean allowedRole = "HR".equals(requesterRole)
                ? java.util.Set.of("HR", "MANAGER", "EMPLOYEE").contains(requestedRole)
                : "MANAGER".equals(requesterRole) && "EMPLOYEE".equals(requestedRole);
        if (!allowedRole) {
            throw new AccessDeniedException("HR chỉ được phân vai trò HR, Manager hoặc Employee; Manager chỉ được phân vai trò Employee.");
        }
    }
}
