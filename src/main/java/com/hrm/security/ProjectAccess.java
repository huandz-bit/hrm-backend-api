package com.hrm.security;

import com.hrm.exception.ResourceNotFoundException;
import com.hrm.repository.ProjectMemberRepository;
import com.hrm.repository.ProjectRepository;
import com.hrm.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProjectAccess {
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;

    public void requireProjectAccount(UserPrincipal user) {
        if (user == null || user.getId() == null ||
                !java.util.Set.of("ADMIN", "MANAGER", "EMPLOYEE").contains(
                        java.util.Objects.toString(user.getSystemRole(), ""))) {
            throw new AccessDeniedException("Bạn không có quyền truy cập dự án.");
        }
    }

    public boolean isAdmin(UserPrincipal user) {
        return user != null && "ADMIN".equals(user.getSystemRole());
    }

    public void requireProject(Long projectId, UserPrincipal user) {
        requireProjectAccount(user);
        if (!isAdmin(user) && !members.existsByProjectIdAndUserId(projectId, user.getId())
                && !projects.existsByIdAndLeaderId(projectId, user.getId())) {
            throw new AccessDeniedException("Bạn không tham gia dự án này.");
        }
    }

    public void requireTask(Long taskId, UserPrincipal user) {
        requireProjectAccount(user);
        if (isAdmin(user)) return;
        Long projectId = tasks.findProjectIdByTaskId(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy công việc."));
        requireProject(projectId, user);
    }
}
