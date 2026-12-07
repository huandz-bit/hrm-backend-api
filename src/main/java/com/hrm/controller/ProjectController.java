package com.hrm.controller;

import com.hrm.dto.ApiResponse;
import com.hrm.dto.PageResponse;
import com.hrm.dto.project.ProjectRequest;
import com.hrm.dto.project.ProjectResponse;
import com.hrm.dto.projectmember.ProjectMemberRequest;
import com.hrm.dto.projectmember.ProjectMemberResponse;
import com.hrm.security.UserPrincipal;
import com.hrm.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import com.hrm.repository.ProjectMemberRepository;
import com.hrm.security.ProjectAccess;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@PreAuthorize("!hasRole('HR')")
@RequestMapping({"/api/projects", "/projects"})
@RequiredArgsConstructor
@Validated
@Tag(name = "Project Management", description = "Project and Project Member management APIs")
public class ProjectController {

    private final ProjectService projectService;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectAccess projectAccess;

    private boolean manager(UserPrincipal user) {
        return user != null && "MANAGER".equalsIgnoreCase(user.getSystemRole());
    }

    private void requireLeader(Long projectId, UserPrincipal user) {
        if (user != null && "ADMIN".equalsIgnoreCase(user.getSystemRole())) return;
        if (!manager(user) || !user.getId().equals(projectService.getById(projectId).getLeaderId())) {
            throw new AccessDeniedException("Chỉ Admin hoặc người chủ trì dự án được thực hiện thao tác này.");
        }
    }

    @GetMapping("/department-memberships")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<ApiResponse<List<java.util.Map<String, Object>>>> getDepartmentMemberships(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal.getDepartmentId() == null)
            return ResponseEntity.ok(ApiResponse.success("Department memberships retrieved", List.of()));
        List<java.util.Map<String, Object>> memberships = projectMemberRepository.findAll().stream()
                .filter(member -> member.getUser().getDepartment() != null
                        && userPrincipal.getDepartmentId().equals(member.getUser().getDepartment().getId()))
                .map(member -> java.util.Map.<String, Object>of(
                        "projectId", member.getProject().getId(),
                        "projectName", member.getProject().getName(),
                        "userId", member.getUser().getId(),
                        "projectRole", member.getEffectiveProjectRole()))
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Department memberships retrieved", memberships));
    }

    @GetMapping
    @Operation(summary = "Get all projects or user's joined projects")
    public ResponseEntity<ApiResponse<?>> getAll(
            @RequestParam(required = false, defaultValue = "false") boolean myProjects,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            Pageable pageable) {
        projectAccess.requireProjectAccount(userPrincipal);
        if (myProjects || !projectAccess.isAdmin(userPrincipal)) {
            List<ProjectResponse> myProjectsList = projectService.getMyProjects(userPrincipal.getId());
            return ResponseEntity.ok(ApiResponse.success("User projects retrieved successfully", myProjectsList));
        }
        Page<ProjectResponse> page = projectService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Projects retrieved successfully", new PageResponse<>(page)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get project by ID")
    public ResponseEntity<ApiResponse<ProjectResponse>> getById(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal userPrincipal) {
        projectAccess.requireProject(id, userPrincipal);
        ProjectResponse response = projectService.getById(id);
        return ResponseEntity.ok(ApiResponse.success("Project retrieved successfully", response));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Create a new project")
    public ResponseEntity<ApiResponse<ProjectResponse>> create(
            @Valid @RequestBody ProjectRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long currentUserId = userPrincipal.getId();
        ProjectResponse response = projectService.create(request, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Project created successfully", response));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing project")
    public ResponseEntity<ApiResponse<ProjectResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody ProjectRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        requireLeader(id, userPrincipal);
        Long currentUserId = userPrincipal != null ? userPrincipal.getId() : 1L;
        ProjectResponse response = projectService.update(id, request, currentUserId);
        return ResponseEntity.ok(ApiResponse.success("Project updated successfully", response));
    }

    @PatchMapping({"/{id}/pause", "/{id}/close"})
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Pause a project while preserving work and activity history")
    public ResponseEntity<ApiResponse<ProjectResponse>> pause(
            @PathVariable Long id, @RequestBody(required = false) PauseRequest request,
            @AuthenticationPrincipal UserPrincipal user) {
        String reason = request == null ? "Đóng dự án" : request.reason();
        return ResponseEntity.ok(ApiResponse.success("Project paused", projectService.pauseProject(id, user.getId(), reason)));
    }

    @PatchMapping("/{id}/resume")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ProjectResponse>> resume(
            @PathVariable Long id, @AuthenticationPrincipal UserPrincipal user) {
        return ResponseEntity.ok(ApiResponse.success("Project resumed", projectService.resumeProject(id, user.getId())));
    }

    public record PauseRequest(String reason) {}

    @PostMapping("/{id}/completion-request")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<ApiResponse<ProjectResponse>> requestCompletion(
            @PathVariable Long id, @AuthenticationPrincipal UserPrincipal user) {
        return ResponseEntity.ok(ApiResponse.success("Completion requested", projectService.requestCompletion(id, user.getId())));
    }

    @PatchMapping("/{id}/completion-request")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ProjectResponse>> decideCompletion(
            @PathVariable Long id, @RequestParam boolean approved,
            @RequestBody(required = false) java.util.Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal user) {
        return ResponseEntity.ok(ApiResponse.success("Completion request reviewed",
                projectService.decideCompletion(id, user.getId(), approved, body == null ? null : body.get("reason"))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Pause a project (legacy endpoint)")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        projectService.pauseProject(id, userPrincipal.getId(), "Đóng dự án");
        return ResponseEntity.ok(ApiResponse.success("Project paused", null));
    }

    // --- Project Member APIs ---

    @GetMapping("/{id}/members")
    @Operation(summary = "Get all members of a project")
    public ResponseEntity<ApiResponse<List<ProjectMemberResponse>>> getMembers(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal userPrincipal) {
        projectAccess.requireProject(id, userPrincipal);
        List<ProjectMemberResponse> members = projectService.getMembers(id);
        return ResponseEntity.ok(ApiResponse.success("Project members retrieved successfully", members));
    }

    @PostMapping("/{id}/members")
    @Operation(summary = "Add a member to a project")
    public ResponseEntity<ApiResponse<ProjectMemberResponse>> addMember(
            @PathVariable Long id,
            @Valid @RequestBody ProjectMemberRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        requireLeader(id, userPrincipal);
        Long currentUserId = userPrincipal != null ? userPrincipal.getId() : 1L;
        ProjectMemberResponse response = projectService.addMember(id, request, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Project member added successfully", response));
    }

    @PutMapping("/{id}/members/{userId}")
    @Operation(summary = "Update member role in project")
    public ResponseEntity<ApiResponse<ProjectMemberResponse>> updateMemberRole(
            @PathVariable Long id,
            @PathVariable Long userId,
            @RequestParam String projectRole,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        requireLeader(id, userPrincipal);
        Long currentUserId = userPrincipal != null ? userPrincipal.getId() : 1L;
        ProjectMemberResponse response = projectService.updateMemberRole(id, userId, projectRole, currentUserId);
        return ResponseEntity.ok(ApiResponse.success("Project member role updated successfully", response));
    }

    @DeleteMapping("/{id}/members/{userId}")
    @Operation(summary = "Remove a member from project")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @PathVariable Long id,
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        requireLeader(id, userPrincipal);
        Long currentUserId = userPrincipal != null ? userPrincipal.getId() : 1L;
        projectService.removeMember(id, userId, currentUserId);
        return ResponseEntity.ok(ApiResponse.success("Project member removed successfully", null));
    }
}
