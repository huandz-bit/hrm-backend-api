package com.hrm.service.impl;

import com.hrm.dto.task.TaskAssignRequest;
import com.hrm.dto.task.TaskRequest;
import com.hrm.dto.task.TaskResponse;
import com.hrm.dto.task.TaskCapacityResponse;
import com.hrm.dto.task.TaskStatusUpdateRequest;
import com.hrm.dto.user.UserResponse;
import com.hrm.entity.*;
import com.hrm.exception.BadRequestException;
import com.hrm.exception.ResourceNotFoundException;
import com.hrm.repository.*;
import com.hrm.service.TaskService;
import com.hrm.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class TaskServiceImpl implements TaskService {

    private static final int MAX_CAPACITY_UNITS = 8;

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final ActivityLogRepository activityLogRepository;
    private final AttachmentRepository attachmentRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional(readOnly = true)
    public Page<TaskResponse> getTasksByProject(Long projectId, String status, Pageable pageable) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }
        String filter = normalizeStatusFilter(status);
        Page<Task> tasks = filter == null ? taskRepository.findByProjectId(projectId, pageable)
                : taskRepository.findByProjectIdAndStatus(projectId, filter, pageable);
        return tasks.map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectList(Long projectId, String status) {
        String filter = normalizeStatusFilter(status);
        List<Task> tasks = filter == null ? taskRepository.findByProjectId(projectId)
                : taskRepository.findByProjectIdAndStatus(projectId, filter);
        return tasks.stream().map(this::mapToResponse).toList();
    }

    private String normalizeStatusFilter(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) return null;
        String filter = status.trim().toUpperCase(java.util.Locale.ROOT);
        return "DONE".equals(filter) ? "COMPLETED" : filter;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TaskResponse> getMyAssignedTasks(Long currentUserId, boolean admin, Pageable pageable) {
        return taskRepository.findAssignedTasksInScope(currentUserId, admin, pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getMyFollowedTasks(Long currentUserId, boolean admin) {
        return taskRepository.findFollowedTasksInScope(currentUserId, admin).stream().map(this::mapToResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TaskResponse getById(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        return mapToResponse(task);
    }

    @Override
    @Transactional(readOnly = true)
    public TaskCapacityResponse checkCapacity(Long assigneeId, String workload, Long excludeTaskId) {
        if (!Set.of("LOW", "MEDIUM", "HIGH").contains(workload)) {
            throw new BadRequestException("Workload must be LOW, MEDIUM, or HIGH.");
        }
        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found with id: " + assigneeId));
        List<Task> openTasks = taskRepository.findByAssigneeIdAndStatusNotIn(assigneeId, List.of("COMPLETED", "CANCELLED"))
                .stream().filter(task -> !task.getId().equals(excludeTaskId)).toList();
        int high = (int) openTasks.stream().filter(task -> "HIGH".equalsIgnoreCase(task.getWorkload())).count();
        int medium = (int) openTasks.stream().filter(task -> "MEDIUM".equalsIgnoreCase(task.getWorkload())).count();
        int low = (int) openTasks.stream().filter(task -> "LOW".equalsIgnoreCase(task.getWorkload()) || task.getWorkload() == null).count();
        int current = high * 4 + medium * 2 + low;
        int added = "HIGH".equals(workload) ? 4 : "MEDIUM".equals(workload) ? 2 : 1;
        int nextLoad = current + added;
        boolean exceeded = nextLoad > MAX_CAPACITY_UNITS;
        String counts = String.format("%d task Cao, %d Trung bình, %d Thấp", high, medium, low);
        return TaskCapacityResponse.builder().assigneeId(assigneeId).highTasks(high).mediumTasks(medium).lowTasks(low)
                .totalOpenTasks(openTasks.size()).currentLoadUnits(current).addedLoadUnits(added).capacityUnits(MAX_CAPACITY_UNITS)
                .exceedsCapacity(exceeded).message(String.format("%s hiện có %d task chưa hoàn thành (%s). Sau khi giao task này, tải là %d/8 đơn vị sức chứa.", assignee.getFullName(), openTasks.size(), counts, nextLoad)).build();
    }

    @Override
    public TaskResponse create(TaskRequest request, Long currentUserId) {
        Project project = lockWritableProject(request.getProjectId());
        if (request.getStatus() != null && !"TODO".equalsIgnoreCase(request.getStatus())) {
            throw new BadRequestException("Công việc mới luôn bắt đầu ở trạng thái Cần làm.");
        }

        User creator = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId));
        rejectEmployeeManagement(creator);

        // Assignee handling
        User assignee = null;
        if (request.getAssigneeId() != null) {
            assignee = userRepository.findById(request.getAssigneeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found with id: " + request.getAssigneeId()));
            validateTaskAssignment(project.getId(), assignee);
            checkCapacity(assignee.getId(), request.getWorkload() != null ? request.getWorkload() : "MEDIUM", null);
        }

        // Dependencies
        Set<Task> dependencies = new HashSet<>();
        if (request.getDependencyTaskIds() != null && !request.getDependencyTaskIds().isEmpty()) {
            List<Task> depTasks = taskRepository.findAllById(request.getDependencyTaskIds());
            dependencies.addAll(depTasks);
        }

        // Followers
        Set<User> followers = new HashSet<>();
        if (request.getFollowerUserIds() != null && !request.getFollowerUserIds().isEmpty()) {
            List<User> followerUsers = userRepository.findAllById(request.getFollowerUserIds());
            followers.addAll(followerUsers);
        }

        Task task = Task.builder()
                .project(project)
                .title(request.getTitle())
                .description(request.getDescription())
                .workload(request.getWorkload() != null ? request.getWorkload() : "MEDIUM")
                .priority(request.getPriority() != null ? request.getPriority() : "MEDIUM")
                .status("TODO")
                .assignee(assignee)
                .createdBy(creator)
                .startDate(request.getStartDate())
                .deadline(request.getDeadline())
                .dependencies(dependencies)
                .followers(followers)
                .build();

        task = taskRepository.save(task);
        if (assignee != null) notificationService.create(assignee.getId(), "TASK_ASSIGNED", "Bạn được giao công việc", "Bạn được giao công việc “" + task.getTitle() + "”.", "/tasks");

        // Activity log
        logActivity(task.getId(), "CREATED", null, "Task created with status " + task.getStatus(), creator);

        return mapToResponse(task);
    }

    @Override
    public TaskResponse update(Long id, TaskRequest request, Long currentUserId) {
        Task task = findWritableTask(id);

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId));
        rejectEmployeeManagement(currentUser);

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getWorkload() != null) {
            task.setWorkload(request.getWorkload());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        if (request.getStartDate() != null) {
            task.setStartDate(request.getStartDate());
        }
        if (request.getDeadline() != null) {
            String oldDeadline = task.getDeadline() != null ? task.getDeadline().toString() : "None";
            task.setDeadline(request.getDeadline());
            logActivity(task.getId(), "DEADLINE_CHANGED", oldDeadline, request.getDeadline().toString(), currentUser);
        }

        if (request.getAssigneeId() != null && (task.getAssignee() == null || !task.getAssignee().getId().equals(request.getAssigneeId()))) {
            User newAssignee = userRepository.findById(request.getAssigneeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found with id: " + request.getAssigneeId()));
            validateTaskAssignment(task.getProject().getId(), newAssignee);
            checkCapacity(newAssignee.getId(), request.getWorkload() != null ? request.getWorkload() : task.getWorkload(), task.getId());

            String oldAssigneeName = task.getAssignee() != null ? task.getAssignee().getFullName() : "Unassigned";
            task.setAssignee(newAssignee);
            logActivity(task.getId(), "ASSIGNEE_CHANGED", oldAssigneeName, newAssignee.getFullName(), currentUser);
            notificationService.create(newAssignee.getId(), "TASK_ASSIGNED", "Bạn được giao công việc", "Bạn được giao công việc “" + task.getTitle() + "”.", "/tasks");
        }

        task = taskRepository.save(task);
        return mapToResponse(task);
    }

    @Override
    public TaskResponse updateStatus(Long id, TaskStatusUpdateRequest request, Long currentUserId) {
        Task task = findWritableTask(id);

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId));
        if (isEmployee(currentUser) && (task.getAssignee() == null || !task.getAssignee().getId().equals(currentUserId))) {
            throw new BadRequestException("Nhân viên chỉ được cập nhật trạng thái công việc được giao cho mình.");
        }

        String nextStatus = request.getStatus().trim().toUpperCase(java.util.Locale.ROOT);
        if (!Set.of("TODO", "IN_PROGRESS", "REVIEW", "COMPLETED", "CANCELLED").contains(nextStatus)) {
            throw new BadRequestException("Trạng thái công việc không hợp lệ.");
        }
        Project project = task.getProject();
        if ("PLANNING".equals(project.getStatus()) && Set.of("REVIEW", "COMPLETED").contains(nextStatus)) {
            throw new BadRequestException("Hãy bắt đầu công việc trước khi gửi duyệt hoặc hoàn thành.");
        }

        if ("COMPLETED".equals(nextStatus)) {
            for (Task dep : task.getDependencies()) {
                if (!"COMPLETED".equalsIgnoreCase(dep.getStatus())) {
                    throw new BadRequestException("Cannot complete task. Dependent task '" + dep.getTitle() + "' is not completed yet.");
                }
            }
        }

        String oldStatus = task.getStatus();
        if ("REVIEW".equalsIgnoreCase(oldStatus) && "IN_PROGRESS".equals(nextStatus)
                && (request.getNote() == null || request.getNote().isBlank())) {
            throw new BadRequestException("Cần nhập lý do từ chối công việc.");
        }
        if (request.getNote() != null && !request.getNote().isBlank()) {
            task.setStatusNote(request.getNote().trim());
        }
        task.setStatus(nextStatus);
        task = taskRepository.save(task);
        if ("PLANNING".equals(project.getStatus()) && "IN_PROGRESS".equals(nextStatus)) {
            project.setStatus("ACTIVE");
            activityLogRepository.save(ActivityLog.builder().entityType("PROJECT").entityId(project.getId())
                    .action("PROJECT_STARTED").oldValue("PLANNING").newValue("ACTIVE")
                    .performedBy(currentUser).build());
        }

        String note = request.getNote() != null ? " (" + request.getNote() + ")" : "";
        logActivity(task.getId(), "STATUS_CHANGED", oldStatus, request.getStatus() + note, currentUser);
        if (task.getAssignee() != null && !task.getAssignee().getId().equals(currentUserId)) {
            String type = "COMPLETED".equalsIgnoreCase(request.getStatus()) ? "TASK_APPROVED" : ("IN_PROGRESS".equalsIgnoreCase(request.getStatus()) && "REVIEW".equalsIgnoreCase(oldStatus) ? "TASK_REJECTED" : "TASK_UPDATED");
            String title = "TASK_APPROVED".equals(type) ? "Công việc đã được phê duyệt" : "TASK_REJECTED".equals(type) ? "Công việc bị từ chối" : "Công việc được cập nhật";
            notificationService.create(task.getAssignee().getId(), type, title, "Công việc “" + task.getTitle() + "” đã được cập nhật." + note, "/tasks");
        }

        return mapToResponse(task);
    }

    @Override
    public TaskResponse assignTask(Long id, TaskAssignRequest request, Long currentUserId) {
        Task task = findWritableTask(id);

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId));
        rejectEmployeeManagement(currentUser);

        User newAssignee = userRepository.findById(request.getAssigneeId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignee not found with id: " + request.getAssigneeId()));

        validateTaskAssignment(task.getProject().getId(), newAssignee);

        String oldAssigneeName = task.getAssignee() != null ? task.getAssignee().getFullName() : "Unassigned";
        task.setAssignee(newAssignee);
        task = taskRepository.save(task);

        String note = request.getNote() != null ? " (" + request.getNote() + ")" : "";
        logActivity(task.getId(), "ASSIGNEE_CHANGED", oldAssigneeName, newAssignee.getFullName() + note, currentUser);
        notificationService.create(newAssignee.getId(), "TASK_ASSIGNED", "Bạn được giao công việc", "Bạn được giao công việc “" + task.getTitle() + "”.", "/tasks");

        return mapToResponse(task);
    }

    @Override
    public TaskResponse addFollower(Long taskId, Long userId, Long currentUserId) {
        Task task = findWritableTask(taskId);

        rejectEmployeeManagement(userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId)));

        User follower = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        task.getFollowers().add(follower);
        task = taskRepository.save(task);
        return mapToResponse(task);
    }

    @Override
    public TaskResponse removeFollower(Long taskId, Long userId, Long currentUserId) {
        Task task = findWritableTask(taskId);

        rejectEmployeeManagement(userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId)));

        task.getFollowers().removeIf(u -> u.getId().equals(userId));
        task = taskRepository.save(task);
        return mapToResponse(task);
    }

    @Override
    public TaskResponse addDependency(Long taskId, Long dependsOnTaskId, Long currentUserId) {
        if (taskId.equals(dependsOnTaskId)) {
            throw new BadRequestException("A task cannot depend on itself");
        }

        Task task = findWritableTask(taskId);

        rejectEmployeeManagement(userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId)));

        Task dependsOnTask = taskRepository.findById(dependsOnTaskId)
                .orElseThrow(() -> new ResourceNotFoundException("Dependency task not found with id: " + dependsOnTaskId));

        task.getDependencies().add(dependsOnTask);
        task = taskRepository.save(task);
        return mapToResponse(task);
    }

    @Override
    public TaskResponse removeDependency(Long taskId, Long dependsOnTaskId, Long currentUserId) {
        Task task = findWritableTask(taskId);

        rejectEmployeeManagement(userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId)));

        task.getDependencies().removeIf(t -> t.getId().equals(dependsOnTaskId));
        task = taskRepository.save(task);
        return mapToResponse(task);
    }

    @Override
    public void delete(Long id, Long currentUserId) {
        Task task = findWritableTask(id);
        rejectEmployeeManagement(userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId)));
        taskRepository.delete(task);
    }

    private Project lockWritableProject(Long projectId) {
        Project project = projectRepository.findByIdForUpdate(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dự án."));
        if (project.isPaused()) {
            throw new BadRequestException("Dự án đang tạm dừng. Hãy tiếp tục dự án trước khi thay đổi công việc.");
        }
        return project;
    }

    private Task findWritableTask(Long taskId) {
        Long projectId = taskRepository.findProjectIdByTaskId(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy công việc."));
        lockWritableProject(projectId);
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy công việc."));
    }

    private boolean isEmployee(User user) {
        return "EMPLOYEE".equalsIgnoreCase(user.getSystemRole());
    }

    private void rejectEmployeeManagement(User user) {
        if (isEmployee(user)) {
            throw new BadRequestException("Nhân viên không có quyền thay đổi cấu hình công việc.");
        }
    }

    private void validateTaskAssignment(Long projectId, User assignee) {
        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assignee.getId())) {
            throw new BadRequestException("Assignee (" + assignee.getFullName() + ") is not a member of this project.");
        }
    }

    private void logActivity(Long taskId, String action, String oldValue, String newValue, User performedBy) {
        ActivityLog log = ActivityLog.builder()
                .entityType("TASK")
                .entityId(taskId)
                .action(action)
                .oldValue(oldValue)
                .newValue(newValue)
                .performedBy(performedBy)
                .build();
        activityLogRepository.save(log);
    }

    private TaskResponse mapToResponse(Task task) {
        boolean isOverdue = task.getDeadline() != null
                && task.getDeadline().isBefore(LocalDateTime.now())
                && !"COMPLETED".equalsIgnoreCase(task.getStatus())
                && !"CANCELLED".equalsIgnoreCase(task.getStatus());

        List<TaskResponse.TaskSimpleResponse> depList = task.getDependencies().stream()
                .map(d -> TaskResponse.TaskSimpleResponse.builder()
                        .id(d.getId())
                        .title(d.getTitle())
                        .status(d.getStatus())
                        .priority(d.getPriority())
                        .build())
                .toList();

        List<UserResponse> followerList = task.getFollowers().stream()
                .map(f -> UserResponse.builder()
                        .id(f.getId())
                        .fullName(f.getFullName())
                        .email(f.getEmail())
                        .departmentId(f.getDepartment() != null ? f.getDepartment().getId() : null)
                        .systemRole(f.getSystemRole())
                        .build())
                .toList();

        int attachmentCount = attachmentRepository.findByEntityTypeAndEntityId("TASK", task.getId()).size();

        return TaskResponse.builder()
                .id(task.getId())
                .projectId(task.getProject().getId())
                .projectName(task.getProject().getName())
                .projectStatus(task.getProject().getStatus())
                .title(task.getTitle())
                .description(task.getDescription())
                .workload(task.getWorkload())
                .priority(task.getPriority())
                .status(task.getStatus())
                .statusNote(task.getStatusNote())
                .assigneeId(task.getAssignee() != null ? task.getAssignee().getId() : null)
                .assigneeName(task.getAssignee() != null ? task.getAssignee().getFullName() : null)
                .assigneeEmail(task.getAssignee() != null ? task.getAssignee().getEmail() : null)
                .departmentId(task.getAssignee() != null && task.getAssignee().getDepartment() != null
                        ? task.getAssignee().getDepartment().getId() : null)
                .departmentName(task.getAssignee() != null && task.getAssignee().getDepartment() != null
                        ? task.getAssignee().getDepartment().getName() : null)
                .createdById(task.getCreatedBy() != null ? task.getCreatedBy().getId() : null)
                .createdByName(task.getCreatedBy() != null ? task.getCreatedBy().getFullName() : null)
                .startDate(task.getStartDate())
                .deadline(task.getDeadline())
                .isOverdue(isOverdue)
                .dependencies(depList)
                .followers(followerList)
                .commentCount(task.getComments() != null ? task.getComments().size() : 0)
                .attachmentCount(attachmentCount)
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }
}
