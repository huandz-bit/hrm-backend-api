package com.hrm.service.impl;

import com.hrm.dto.project.ProjectRequest;
import com.hrm.dto.project.ProjectResponse;
import com.hrm.dto.projectmember.ProjectMemberRequest;
import com.hrm.dto.projectmember.ProjectMemberResponse;
import com.hrm.entity.*;
import com.hrm.exception.BadRequestException;
import com.hrm.exception.ResourceNotFoundException;
import com.hrm.repository.*;
import com.hrm.service.ProjectService;
import com.hrm.service.ChatService;
import com.hrm.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final ActivityLogRepository activityLogRepository;
    private final NotificationService notificationService;
    private final ChatService chatService;

    @Override
    @Transactional(readOnly = true)
    public Page<ProjectResponse> getAll(Pageable pageable) {
        return projectRepository.findAll(pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponse> getMyProjects(Long currentUserId) {
        return projectRepository.findProjectsByMemberUserId(currentUserId)
                .stream().map(this::mapToResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectResponse getById(Long id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
        return mapToResponse(project);
    }

    @Override
    public ProjectResponse create(ProjectRequest request, Long currentUserId) {
        User creator = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(creator.getSystemRole());
        if (!isAdmin && !"MANAGER".equalsIgnoreCase(creator.getSystemRole())) {
            throw new org.springframework.security.access.AccessDeniedException("Chỉ Admin và Manager được tạo dự án.");
        }

        User leader = creator;
        if (isAdmin && request.getLeaderId() != null && !request.getLeaderId().equals(creator.getId())) {
            leader = userRepository.findById(request.getLeaderId())
                    .orElseThrow(() -> new ResourceNotFoundException("Leader user not found with id: " + request.getLeaderId()));
        }

        Project project = Project.builder()
                .name(request.getName())
                .description(request.getDescription())
                .leader(leader)
                .status("PLANNING")
                .startDate(request.getStartDate() != null ? request.getStartDate() : LocalDateTime.now())
                .endDate(request.getEndDate())
                .createdBy(creator)
                .build();

        project = projectRepository.save(project);

        // Auto-add leader as PROJECT_LEADER in project_members
        ProjectMember leaderMember = ProjectMember.builder()
                .id(new ProjectMemberId(project.getId(), leader.getId()))
                .project(project)
                .user(leader)
                .projectRole("PROJECT_LEADER")
                .joinedAt(LocalDateTime.now())
                .build();
        projectMemberRepository.save(leaderMember);

        // If creator is not the leader, add creator as PROJECT_MEMBER
        if (!creator.getId().equals(leader.getId())) {
            ProjectMember creatorMember = ProjectMember.builder()
                    .id(new ProjectMemberId(project.getId(), creator.getId()))
                    .project(project)
                    .user(creator)
                    .projectRole("PROJECT_MEMBER")
                    .joinedAt(LocalDateTime.now())
                    .build();
            projectMemberRepository.save(creatorMember);
        }
        chatService.syncProjectConversation(project.getId());

        // Log Activity
        ActivityLog log = ActivityLog.builder()
                .entityType("PROJECT")
                .entityId(project.getId())
                .action("CREATED")
                .newValue("Project created with status " + project.getStatus())
                .performedBy(creator)
                .build();
        activityLogRepository.save(log);

        return mapToResponse(project);
    }

    @Override
    public ProjectResponse update(Long id, ProjectRequest request, Long currentUserId) {
        Project project = projectForUpdate(id);

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId));

        if (request.getLeaderId() != null && !request.getLeaderId().equals(project.getLeader().getId())) {
            if (!"ADMIN".equals(currentUser.getSystemRole())) {
                throw new org.springframework.security.access.AccessDeniedException("Chỉ Admin được thay đổi người chủ trì.");
            }
            User newLeader = userRepository.findById(request.getLeaderId())
                    .orElseThrow(() -> new ResourceNotFoundException("Leader user not found with id: " + request.getLeaderId()));
            project.setLeader(newLeader);

            for (ProjectMember member : projectMemberRepository.findByProjectId(project.getId())) {
                if (!newLeader.getId().equals(member.getUser().getId())
                        && "PROJECT_LEADER".equalsIgnoreCase(member.getProjectRole())) {
                    member.setProjectRole("MEMBER");
                }
            }

            // Update or add new leader in project_members
            ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(project.getId(), newLeader.getId())
                    .orElse(ProjectMember.builder()
                            .id(new ProjectMemberId(project.getId(), newLeader.getId()))
                            .project(project)
                            .user(newLeader)
                            .build());
            member.setProjectRole("PROJECT_LEADER");
            projectMemberRepository.save(member);
            chatService.syncProjectConversation(project.getId());
        }

        project.setName(request.getName());
        project.setDescription(request.getDescription());
        if (request.getStatus() != null && !request.getStatus().equals(project.getStatus())) {
            throw new BadRequestException("Hãy chuyển trạng thái bằng thao tác trong vòng đời dự án.");
        }
        if (request.getStartDate() != null) {
            project.setStartDate(request.getStartDate());
        }
        if (request.getEndDate() != null) {
            project.setEndDate(request.getEndDate());
        }

        project = projectRepository.save(project);

        ActivityLog log = ActivityLog.builder()
                .entityType("PROJECT")
                .entityId(project.getId())
                .action("UPDATED")
                .newValue("Project details updated")
                .performedBy(currentUser)
                .build();
        activityLogRepository.save(log);

        return mapToResponse(project);
    }

    @Override
    public ProjectResponse pauseProject(Long id, Long currentUserId, String reason) {
        Project project = projectForUpdate(id);
        User actor = requireLifecycleOperator(project, currentUserId);
        if (project.isPaused()) return mapToResponse(project);
        if (!"PLANNING".equals(project.getStatus()) && !project.isActive()) {
            throw new BadRequestException("Chỉ có thể tạm dừng dự án đang lập kế hoạch hoặc đang thực hiện.");
        }
        String normalizedReason = reason == null ? "" : reason.trim();
        if (normalizedReason.isEmpty() || normalizedReason.length() > 1000) {
            throw new BadRequestException("Nhập lý do tạm dừng từ 1 đến 1000 ký tự.");
        }
        project.setStatusBeforePause(project.isActive() ? "ACTIVE" : "PLANNING");
        project.setPauseReason(normalizedReason);
        project.setStatus("FROZEN");
        activityLogRepository.save(ActivityLog.builder().entityType("PROJECT").entityId(id)
                .action("PROJECT_PAUSED").oldValue(project.getStatusBeforePause())
                .newValue(normalizedReason).performedBy(actor).build());
        return mapToResponse(project);
    }

    @Override
    public ProjectResponse resumeProject(Long id, Long currentUserId) {
        Project project = projectForUpdate(id);
        User actor = requireLifecycleOperator(project, currentUserId);
        if (!project.isPaused()) {
            throw new BadRequestException("Chỉ có thể tiếp tục dự án đang tạm dừng.");
        }
        String next = project.getStatusBeforePause();
        if (!"PLANNING".equals(next) && !"ACTIVE".equals(next)) {
            // Older records had no saved phase; infer it from tasks already worked on.
            next = taskRepository.existsByProjectIdAndStatusIn(id, List.of("IN_PROGRESS", "REVIEW", "COMPLETED"))
                    ? "ACTIVE" : "PLANNING";
        }
        project.setStatus(next);
        project.setStatusBeforePause(null);
        project.setPauseReason(null);
        activityLogRepository.save(ActivityLog.builder().entityType("PROJECT").entityId(id)
                .action("PROJECT_RESUMED").oldValue("FROZEN").newValue(next).performedBy(actor).build());
        return mapToResponse(project);
    }

    private User requireLifecycleOperator(Project project, Long currentUserId) {
        User actor = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng."));
        if ("ADMIN".equals(actor.getSystemRole())
                || ("MANAGER".equals(actor.getSystemRole()) && currentUserId.equals(project.getLeader().getId()))) {
            return actor;
        }
        throw new org.springframework.security.access.AccessDeniedException(
                "Chỉ Admin hoặc người chủ trì được chuyển trạng thái dự án.");
    }

    @Override
    public ProjectResponse requestCompletion(Long id, Long currentUserId) {
        Project project = projectForUpdate(id);
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người yêu cầu."));
        if (!"MANAGER".equals(user.getSystemRole()) || !currentUserId.equals(project.getLeader().getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Chỉ người chủ trì được gửi yêu cầu.");
        }
        if ("PENDING".equals(project.getCompletionStatus())) {
            throw new BadRequestException("Dự án đã có yêu cầu đang chờ duyệt.");
        }
        validateCompletion(project);
        project.setCompletionStatus("PENDING");
        project.setCompletionReason(null);
        logCompletion(project, user, "PROJECT_COMPLETION_REQUESTED", null);
        return mapToResponse(project);
    }

    @Override
    public ProjectResponse decideCompletion(Long id, Long currentUserId, boolean approved, String reason) {
        Project project = projectForUpdate(id);
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người duyệt."));
        if (!"ADMIN".equals(user.getSystemRole())) {
            throw new org.springframework.security.access.AccessDeniedException("Chỉ Admin được duyệt yêu cầu.");
        }
        if (project.isPaused()) {
            throw new BadRequestException("Hãy tiếp tục dự án trước khi xử lý yêu cầu hoàn thành.");
        }
        if (!"PENDING".equals(project.getCompletionStatus())) {
            throw new BadRequestException("Dự án không có yêu cầu đang chờ duyệt.");
        }
        if (approved) {
            validateCompletion(project);
            project.setStatus("COMPLETED");
            project.setCompletionStatus("APPROVED");
        } else {
            if (reason == null || reason.isBlank() || reason.trim().length() > 1000) {
                throw new BadRequestException("Nhập lý do từ chối từ 1 đến 1000 ký tự.");
            }
            project.setCompletionStatus("REJECTED");
            project.setCompletionReason(reason.trim());
        }
        logCompletion(project, user, approved ? "PROJECT_COMPLETED" : "PROJECT_COMPLETION_REJECTED", project.getCompletionReason());
        return mapToResponse(project);
    }

    private Project projectForUpdate(Long id) {
        return projectRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dự án: " + id));
    }

    private void validateCompletion(Project project) {
        if (!project.isActive()) {
            throw new BadRequestException("Chỉ dự án đang thực hiện mới được gửi duyệt hoàn thành.");
        }
        if (taskRepository.countByProjectIdAndStatus(project.getId(), "COMPLETED") == 0
                || !taskRepository.findIncompleteTasksByProject(project.getId()).isEmpty()) {
            throw new BadRequestException("Dự án cần có công việc hoàn thành và không còn công việc đang mở.");
        }
    }

    private void logCompletion(Project project, User user, String action, String reason) {
        activityLogRepository.save(ActivityLog.builder().entityType("PROJECT").entityId(project.getId())
                .action(action).newValue(reason).performedBy(user).build());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> getMembers(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }
        return projectMemberRepository.findByProjectId(projectId)
                .stream().map(this::mapMemberToResponse).toList();
    }

    @Override
    public ProjectMemberResponse addMember(Long projectId, ProjectMemberRequest request, Long currentUserId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + request.getUserId()));

        if (projectMemberRepository.existsByProjectIdAndUserId(projectId, user.getId())) {
            throw new BadRequestException("User is already a member of this project");
        }

        // Rule: only 1 leader at a time
        if ("PROJECT_LEADER".equalsIgnoreCase(request.getProjectRole())) {
            throw new BadRequestException("Project can only have one Project Leader at a time. Update project leader instead.");
        }

        ProjectMember member = ProjectMember.builder()
                .id(new ProjectMemberId(projectId, user.getId()))
                .project(project)
                .user(user)
                .projectRole(request.getProjectRole())
                .joinedAt(LocalDateTime.now())
                .build();

        member = projectMemberRepository.save(member);
        chatService.syncProjectConversation(projectId);
        notificationService.create(user.getId(), "PROJECT_ADDED", "Bạn đã được thêm vào dự án", "Bạn đã được thêm vào dự án “" + project.getName() + "”.", "/employee-projects");
        return mapMemberToResponse(member);
    }

    @Override
    public ProjectMemberResponse updateMemberRole(Long projectId, Long userId, String newRole, Long currentUserId) {
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found for user: " + userId));

        if (userId.equals(member.getProject().getLeader().getId())) {
            throw new BadRequestException("Đổi người chủ trì trong phần chỉnh sửa dự án.");
        }
        if ("PROJECT_LEADER".equalsIgnoreCase(newRole)) {
            throw new BadRequestException("Cannot assign PROJECT_LEADER role here. Use update project leader.");
        }

        member.setProjectRole(newRole);
        member = projectMemberRepository.save(member);
        return mapMemberToResponse(member);
    }

    @Override
    public void removeMember(Long projectId, Long userId, Long currentUserId) {
        Project project = projectForUpdate(projectId);

        if (project.getLeader().getId().equals(userId)) {
            throw new BadRequestException("Cannot remove the Project Leader from the project.");
        }

        project.getMembers().removeIf(member -> userId.equals(member.getUser().getId()));
    }

    private ProjectResponse mapToResponse(Project project) {
        long totalTasks = taskRepository.countByProjectId(project.getId());
        long completedTasks = taskRepository.countByProjectIdAndStatus(project.getId(), "COMPLETED");
        double progress = totalTasks > 0 ? ((double) completedTasks / totalTasks) * 100 : 0.0;

        return ProjectResponse.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .leaderId(project.getLeader() != null ? project.getLeader().getId() : null)
                .leaderName(project.getLeader() != null ? project.getLeader().getFullName() : null)
                .createdById(project.getCreatedBy() != null ? project.getCreatedBy().getId() : null)
                .createdByName(project.getCreatedBy() != null ? project.getCreatedBy().getFullName() : null)
                .status(project.getStatus())
                .pauseReason(project.getPauseReason())
                .completionStatus(project.getCompletionStatus())
                .completionReason(project.getCompletionReason())
                .startDate(project.getStartDate())
                .endDate(project.getEndDate())
                .memberCount(project.getMembers() != null ? project.getMembers().size() : 0)
                .totalTasks((int) totalTasks)
                .completedTasks((int) completedTasks)
                .progressPercentage(Math.round(progress * 10.0) / 10.0)
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .build();
    }

    private ProjectMemberResponse mapMemberToResponse(ProjectMember member) {
        return ProjectMemberResponse.builder()
                .projectId(member.getProject().getId())
                .userId(member.getUser().getId())
                .fullName(member.getUser().getFullName())
                .email(member.getUser().getEmail())
                .departmentId(member.getUser().getDepartment() != null ? member.getUser().getDepartment().getId() : null)
                .departmentName(member.getUser().getDepartment() != null ? member.getUser().getDepartment().getName() : null)
                .projectRole(member.getEffectiveProjectRole())
                .joinedAt(member.getJoinedAt())
                .build();
    }
}
