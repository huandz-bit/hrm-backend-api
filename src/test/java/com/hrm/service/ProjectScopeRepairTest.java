package com.hrm.service;

import com.hrm.controller.ActivityLogController;
import com.hrm.controller.ProjectController;
import com.hrm.controller.TaskCommentController;
import com.hrm.controller.TaskController;
import com.hrm.dto.comment.CommentRequest;
import com.hrm.dto.project.ProjectRequest;
import com.hrm.dto.task.TaskRequest;
import com.hrm.dto.task.TaskStatusUpdateRequest;
import com.hrm.entity.Project;
import com.hrm.entity.ProjectMember;
import com.hrm.entity.Task;
import com.hrm.entity.TaskComment;
import com.hrm.entity.User;
import com.hrm.exception.BadRequestException;
import com.hrm.exception.ResourceNotFoundException;
import com.hrm.repository.*;
import com.hrm.security.ProjectAccess;
import com.hrm.security.UserPrincipal;
import com.hrm.service.impl.ProjectServiceImpl;
import com.hrm.service.impl.TaskCommentServiceImpl;
import com.hrm.service.impl.TaskServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectScopeRepairTest {
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final ProjectMemberRepository members = mock(ProjectMemberRepository.class);
    private final TaskRepository tasks = mock(TaskRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ActivityLogRepository audit = mock(ActivityLogRepository.class);
    private final ProjectAccess access = new ProjectAccess(projects, members, tasks);
    private final UserPrincipal employee = principal(3L, "EMPLOYEE");
    private final UserPrincipal admin = principal(1L, "ADMIN");

    @Test
    void employeeListsAndReadsOnlyProjectsInScope() {
        var service = mock(ProjectService.class);
        var controller = new ProjectController(service, members, access);
        var taskService = mock(TaskService.class);
        var taskController = new TaskController(taskService, tasks, projects, access);
        var page = PageRequest.of(0, 20);
        when(tasks.findProjectIdByTaskId(9L)).thenReturn(Optional.of(8L));

        controller.getAll(false, employee, page);
        verify(service).getMyProjects(3L);
        verify(service, never()).getAll(page);
        assertThrows(AccessDeniedException.class, () -> controller.getById(8L, employee));
        assertThrows(AccessDeniedException.class, () -> controller.getMembers(8L, employee));
        assertThrows(AccessDeniedException.class, () -> taskController.getTasksByProject(8L, null, true, employee, page));
        assertThrows(AccessDeniedException.class, () -> taskController.getById(9L, employee));
        verifyNoInteractions(taskService);

        when(members.existsByProjectIdAndUserId(8L, 3L)).thenReturn(true);
        taskController.getById(9L, employee);
        verify(taskService).getById(9L);
        controller.getMembers(8L, employee);
        controller.getMembers(7L, admin);
        verify(service).getMembers(8L);
        verify(service).getMembers(7L);
    }

    @Test
    void commentsAndLogsRequireProjectAccess() {
        var logs = mock(ActivityLogService.class);
        var comments = mock(TaskCommentService.class);
        var commentController = new TaskCommentController(comments, access);
        var logsController = new ActivityLogController(logs, access);
        var page = PageRequest.of(0, 20);
        when(tasks.findProjectIdByTaskId(9L)).thenReturn(Optional.of(8L));

        assertThrows(AccessDeniedException.class, () -> commentController.getComments(9L, employee));
        assertThrows(AccessDeniedException.class, () -> commentController.addComment(9L, new CommentRequest(), employee));
        assertThrows(AccessDeniedException.class, () -> logsController.getLogs("TASK", 9L, false, employee, page));
        assertThrows(AccessDeniedException.class, () -> logsController.getLogs("PROJECT", 8L, false, principal(4L, "HR"), page));
        assertThrows(BadRequestException.class, () -> logsController.getLogs("OTHER", 8L, false, admin, page));
        verifyNoInteractions(logs, comments);

        when(members.existsByProjectIdAndUserId(8L, 3L)).thenReturn(true);
        commentController.getComments(9L, employee);
        logsController.getLogs("task", 9L, false, employee, page);
        verify(comments).getCommentsByTaskId(9L);
        verify(logs).getLogs("TASK", 9L);
    }

    @Test
    void commentDeletionRequiresOwnerOrAdminAndMatchingTask() {
        var repository = mock(TaskCommentRepository.class);
        var service = new TaskCommentServiceImpl(repository, tasks, users, audit);
        var comment = TaskComment.builder().id(6L).user(User.builder().id(3L).build()).build();
        when(repository.findByIdAndTaskId(6L, 9L)).thenReturn(Optional.of(comment));

        assertThrows(AccessDeniedException.class, () -> service.deleteComment(9L, 6L, 4L, false));
        assertThrows(ResourceNotFoundException.class, () -> service.deleteComment(8L, 6L, 1L, true));
        verify(repository, never()).delete(comment);
        service.deleteComment(9L, 6L, 3L, false);
        service.deleteComment(9L, 6L, 1L, true);
        verify(repository, times(2)).delete(comment);
    }

    @Test
    void leaderTransferKeepsPreviousLeaderAsMemberAndHelpsLegacyLabels() {
        var oldLeader = User.builder().id(2L).systemRole("MANAGER").build();
        var newLeader = User.builder().id(3L).systemRole("MANAGER").build();
        var project = Project.builder().id(8L).leader(oldLeader).build();
        var oldMembership = ProjectMember.builder().project(project).user(oldLeader).projectRole("PROJECT_LEADER").build();
        var newMembership = ProjectMember.builder().project(project).user(newLeader).projectRole("MEMBER").build();
        when(projects.findByIdForUpdate(8L)).thenReturn(Optional.of(project));
        when(projects.save(project)).thenReturn(project);
        when(users.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).systemRole("ADMIN").build()));
        when(users.findById(3L)).thenReturn(Optional.of(newLeader));
        when(members.findByProjectId(8L)).thenReturn(List.of(oldMembership, newMembership));
        when(members.findByProjectIdAndUserId(8L, 3L)).thenReturn(Optional.of(newMembership));
        var service = projectService();

        assertEquals(3L, service.update(8L, ProjectRequest.builder().name("Updated").leaderId(3L).build(), 1L).getLeaderId());
        assertEquals("MEMBER", oldMembership.getProjectRole());
        assertEquals("PROJECT_LEADER", newMembership.getProjectRole());
        oldMembership.setProjectRole("PROJECT_LEADER");
        assertEquals("MEMBER", oldMembership.getEffectiveProjectRole());
        assertThrows(BadRequestException.class, () -> service.updateMemberRole(8L, 3L, "MEMBER", 1L));
    }

    @Test
    void adminAndActualLeaderCanPauseAndRestoreThePreviousPhase() {
        var leader = User.builder().id(2L).systemRole("MANAGER").build();
        var project = Project.builder().id(8L).leader(leader).status("PLANNING").build();
        when(projects.findByIdForUpdate(8L)).thenReturn(Optional.of(project));
        when(users.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).systemRole("ADMIN").build()));
        when(users.findById(2L)).thenReturn(Optional.of(leader));
        when(users.findById(3L)).thenReturn(Optional.of(User.builder().id(3L).systemRole("MANAGER").build()));
        var service = projectService();

        assertThrows(AccessDeniedException.class, () -> service.pauseProject(8L, 3L, "QA"));
        assertThrows(BadRequestException.class, () -> service.pauseProject(8L, 2L, " "));
        assertEquals("FROZEN", service.pauseProject(8L, 2L, "  Chờ đối tác  ").getStatus());
        assertEquals("Chờ đối tác", service.pauseProject(8L, 1L, "Lần bấm lại").getPauseReason());
        assertThrows(AccessDeniedException.class, () -> service.resumeProject(8L, 3L));
        assertEquals("PLANNING", service.resumeProject(8L, 1L).getStatus());
        project.setStatus("IN_PROGRESS");
        service.pauseProject(8L, 1L, "Chờ xác nhận");
        assertEquals("ACTIVE", service.resumeProject(8L, 2L).getStatus());
        verify(audit, times(2)).save(argThat(log -> "PROJECT_PAUSED".equals(log.getAction())));
    }

    @Test
    void removingMemberUpdatesTheOwningProjectCollection() {
        var leader = User.builder().id(2L).build();
        var project = Project.builder().id(8L).leader(leader).build();
        var leaderMembership = ProjectMember.builder().project(project).user(leader).build();
        var member = ProjectMember.builder().project(project).user(User.builder().id(3L).build()).build();
        project.getMembers().addAll(List.of(leaderMembership, member));
        when(projects.findByIdForUpdate(8L)).thenReturn(Optional.of(project));

        var service = projectService();
        service.removeMember(8L, 3L, 2L);
        assertEquals(List.of(leaderMembership), project.getMembers());
        assertThrows(BadRequestException.class, () -> service.removeMember(8L, 2L, 2L));
    }

    @Test
    void firstTaskStartActivatesProjectAndPausingBlocksTaskChanges() {
        var leader = User.builder().id(2L).systemRole("MANAGER").build();
        var project = Project.builder().id(8L).leader(leader).status("PLANNING").build();
        var task = Task.builder().id(9L).project(project).status("TODO").title("Công việc").build();
        when(users.findById(2L)).thenReturn(Optional.of(leader));
        when(projects.findByIdForUpdate(8L)).thenReturn(Optional.of(project));
        when(tasks.findProjectIdByTaskId(9L)).thenReturn(Optional.of(8L));
        when(tasks.findById(9L)).thenReturn(Optional.of(task));
        when(tasks.save(any(Task.class))).thenAnswer(invocation -> {
            Task saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(10L);
            return saved;
        });
        var service = new TaskServiceImpl(tasks, projects, members, users, audit,
                mock(AttachmentRepository.class), mock(NotificationService.class));
        var newTask = TaskRequest.builder().projectId(8L).title("Task chuẩn bị").build();
        var start = TaskStatusUpdateRequest.builder().status("IN_PROGRESS").build();

        assertEquals("TODO", service.create(newTask, 2L).getStatus());
        assertEquals("PLANNING", project.getStatus());
        assertEquals("IN_PROGRESS", service.updateStatus(9L, start, 2L).getStatus());
        assertEquals("ACTIVE", project.getStatus());
        service.updateStatus(9L, start, 2L);
        verify(audit, times(1)).save(argThat(log -> "PROJECT_STARTED".equals(log.getAction())));

        projectService().pauseProject(8L, 2L, "Đối tác hủy hợp đồng");
        assertThrows(BadRequestException.class, () -> service.create(newTask, 2L));
        assertThrows(BadRequestException.class, () -> service.updateStatus(9L, start, 2L));
        assertThrows(BadRequestException.class, () -> service.delete(9L, 2L));
        assertEquals("IN_PROGRESS", service.getById(9L).getStatus());
        assertEquals("ACTIVE", projectService().resumeProject(8L, 2L).getStatus());
        assertEquals("IN_PROGRESS", service.getById(9L).getStatus());
    }

    private ProjectServiceImpl projectService() {
        return new ProjectServiceImpl(projects, members, users, tasks, audit,
                mock(NotificationService.class), mock(ChatService.class));
    }

    private UserPrincipal principal(Long id, String role) {
        return UserPrincipal.builder().id(id).systemRole(role).build();
    }
}
