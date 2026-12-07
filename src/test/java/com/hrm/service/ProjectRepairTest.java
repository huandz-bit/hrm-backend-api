package com.hrm.service;

import com.hrm.controller.ProjectController;
import com.hrm.controller.TaskController;
import com.hrm.dto.project.ProjectRequest;
import com.hrm.dto.project.ProjectResponse;
import com.hrm.dto.task.TaskRequest;
import com.hrm.dto.task.TaskStatusUpdateRequest;
import com.hrm.entity.Project;
import com.hrm.entity.ProjectMember;
import com.hrm.entity.Task;
import com.hrm.entity.User;
import com.hrm.exception.BadRequestException;
import com.hrm.repository.*;
import com.hrm.security.UserPrincipal;
import com.hrm.security.ProjectAccess;
import com.hrm.service.impl.ProjectServiceImpl;
import com.hrm.service.impl.TaskServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;

class ProjectRepairTest {
    private final TaskRepository tasks = mock(TaskRepository.class);
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final ProjectMemberRepository members = mock(ProjectMemberRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ActivityLogRepository audit = mock(ActivityLogRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final ProjectAccess projectAccess = new ProjectAccess(projects, members, tasks);

    @Test
    void managerCanCreateWithoutPriorMembershipAndBecomesLeader() {
        var manager = User.builder().id(2L).systemRole("MANAGER").build();
        when(users.findById(2L)).thenReturn(Optional.of(manager));
        when(projects.save(any(Project.class))).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            project.setId(10L);
            return project;
        });
        var service = new ProjectServiceImpl(projects, members, users, tasks, audit, notifications, mock(ChatService.class));
        var request = ProjectRequest.builder().name("Dự án mới").leaderId(9L).status("COMPLETED").build();

        var created = service.create(request, 2L);

        assertEquals(2L, created.getLeaderId());
        assertEquals(2L, created.getCreatedById());
        assertEquals("PLANNING", created.getStatus());
        var membership = ArgumentCaptor.forClass(ProjectMember.class);
        verify(members).save(membership.capture());
        assertEquals(2L, membership.getValue().getUser().getId());
        assertEquals("PROJECT_LEADER", membership.getValue().getProjectRole());
        verify(users, never()).findById(9L);
    }

    @Test
    void projectCreationAllowsAdminToPickLeaderAndRejectsEmployeeAndHr() {
        var admin = User.builder().id(1L).systemRole("ADMIN").build();
        var manager = User.builder().id(2L).systemRole("MANAGER").build();
        var employee = User.builder().id(3L).systemRole("EMPLOYEE").build();
        var hr = User.builder().id(4L).systemRole("HR").build();
        for (User user : List.of(admin, manager, employee, hr)) {
            when(users.findById(user.getId())).thenReturn(Optional.of(user));
        }
        when(projects.save(any(Project.class))).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            project.setId(10L);
            return project;
        });
        var service = new ProjectServiceImpl(projects, members, users, tasks, audit, notifications, mock(ChatService.class));
        var request = ProjectRequest.builder().name("Dự án mới").leaderId(2L).build();

        assertThrows(AccessDeniedException.class, () -> service.create(request, 3L));
        assertThrows(AccessDeniedException.class, () -> service.create(request, 4L));
        assertEquals(2L, service.create(request, 1L).getLeaderId());
        verify(projects).save(any(Project.class));
    }

    @Test
    void statusFilterAppliesToListAndPage() {
        var page = PageRequest.of(0, 20);
        when(projects.existsById(1L)).thenReturn(true);
        when(tasks.findByProjectIdAndStatus(1L, "COMPLETED", page)).thenReturn(Page.empty());
        var service = new TaskServiceImpl(tasks, projects, members, users, audit,
                mock(AttachmentRepository.class), notifications);

        service.getTasksByProject(1L, "COMPLETED", page);
        service.getTasksByProjectList(1L, "done");
        service.getTasksByProjectList(1L, "ALL");

        verify(tasks).findByProjectIdAndStatus(1L, "COMPLETED", page);
        verify(tasks).findByProjectIdAndStatus(1L, "COMPLETED");
        verify(tasks).findByProjectId(1L);
        verify(tasks, never()).findByProjectId(1L, page);
    }

    @Test
    void completionCanBeRejectedResubmittedAndApproved() {
        var leader = User.builder().id(2L).systemRole("MANAGER").build();
        var admin = User.builder().id(3L).systemRole("ADMIN").build();
        var project = Project.builder().id(1L).leader(leader).status("ACTIVE").build();
        when(projects.findByIdForUpdate(1L)).thenReturn(Optional.of(project));
        when(users.findById(2L)).thenReturn(Optional.of(leader));
        when(users.findById(3L)).thenReturn(Optional.of(admin));
        when(tasks.countByProjectIdAndStatus(1L, "COMPLETED")).thenReturn(1L);
        var service = new ProjectServiceImpl(projects, members, users, tasks, audit, notifications, mock(ChatService.class));

        assertEquals("PENDING", service.requestCompletion(1L, 2L).getCompletionStatus());
        assertThrows(BadRequestException.class, () -> service.requestCompletion(1L, 2L));
        assertThrows(AccessDeniedException.class, () -> service.decideCompletion(1L, 2L, true, null));
        assertThrows(BadRequestException.class, () -> service.decideCompletion(1L, 3L, false, " "));
        assertEquals("Thiếu nghiệm thu", service.decideCompletion(1L, 3L, false, "Thiếu nghiệm thu").getCompletionReason());
        assertEquals("PENDING", service.requestCompletion(1L, 2L).getCompletionStatus());

        when(tasks.findIncompleteTasksByProject(1L)).thenReturn(List.of(new Task()));
        assertThrows(BadRequestException.class, () -> service.decideCompletion(1L, 3L, true, null));
        when(tasks.findIncompleteTasksByProject(1L)).thenReturn(List.of());
        var approved = service.decideCompletion(1L, 3L, true, null);
        assertEquals("APPROVED", approved.getCompletionStatus());
        assertEquals("COMPLETED", approved.getStatus());
        assertNull(approved.getCompletionReason());
    }

    @Test
    void employeeCannotMutateProjectOrItsMembers() {
        var service = mock(ProjectService.class);
        var controller = new ProjectController(service, members, projectAccess);
        var employee = UserPrincipal.builder().id(2L).systemRole("EMPLOYEE").build();

        assertThrows(AccessDeniedException.class, () -> controller.update(1L, new ProjectRequest(), employee));
        assertThrows(AccessDeniedException.class, () -> controller.updateMemberRole(1L, 3L, "MEMBER", employee));
        verifyNoInteractions(service);
    }

    @Test
    void onlyAdminAndActualLeaderMayEditTheProject() {
        var service = mock(ProjectService.class);
        var controller = new ProjectController(service, members, projectAccess);
        var request = new ProjectRequest();
        var admin = UserPrincipal.builder().id(4L).systemRole("ADMIN").build();
        var leader = UserPrincipal.builder().id(2L).systemRole("MANAGER").build();
        var otherManager = UserPrincipal.builder().id(3L).systemRole("MANAGER").build();
        when(service.getById(1L)).thenReturn(ProjectResponse.builder().leaderId(2L).build());

        assertThrows(AccessDeniedException.class, () -> controller.update(1L, request, otherManager));
        controller.update(1L, request, leader);
        controller.update(1L, request, admin);

        verify(service, never()).update(1L, request, 3L);
        verify(service).update(1L, request, 2L);
        verify(service).update(1L, request, 4L);
    }

    @Test
    void assignedManagerMaySubmitWorkButCannotManageAnotherLeadersTasks() {
        var service = mock(TaskService.class);
        var controller = new TaskController(service, tasks, projects, projectAccess);
        var admin = UserPrincipal.builder().id(4L).systemRole("ADMIN").build();
        var leader = UserPrincipal.builder().id(2L).systemRole("MANAGER").build();
        var otherManager = UserPrincipal.builder().id(3L).systemRole("MANAGER").build();
        var project = Project.builder().id(1L).leader(User.builder().id(2L).build()).build();
        when(projects.existsByIdAndLeaderId(1L, 2L)).thenReturn(true);
        when(tasks.findProjectIdByTaskId(9L)).thenReturn(Optional.of(1L));
        when(members.existsByProjectIdAndUserId(1L, 3L)).thenReturn(true);
        when(tasks.findById(9L)).thenReturn(Optional.of(Task.builder().id(9L).project(project)
                .assignee(User.builder().id(3L).build()).status("IN_PROGRESS").build()));
        var request = new TaskRequest();
        request.setProjectId(1L);
        var submit = new TaskStatusUpdateRequest();
        submit.setStatus("REVIEW");
        var approve = new TaskStatusUpdateRequest();
        approve.setStatus("COMPLETED");

        assertThrows(AccessDeniedException.class, () -> controller.create(request, otherManager));
        assertThrows(AccessDeniedException.class, () -> controller.update(9L, request, otherManager));
        assertThrows(AccessDeniedException.class, () -> controller.updateStatus(9L, approve, otherManager));
        controller.updateStatus(9L, submit, otherManager);
        controller.create(request, leader);
        controller.update(9L, request, leader);
        controller.create(request, admin);
        controller.update(9L, request, admin);

        verify(service).updateStatus(9L, submit, 3L);
        verify(service, never()).updateStatus(9L, approve, 3L);
        verify(service).create(request, 2L);
        verify(service).create(request, 4L);
        verify(service).update(9L, request, 2L);
        verify(service).update(9L, request, 4L);
    }
}
