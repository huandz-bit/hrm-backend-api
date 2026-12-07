package com.hrm.dto.task;

import com.hrm.dto.user.UserResponse;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskResponse {

    private Long id;
    private Long projectId;
    private String projectName;
    private String projectStatus;
    private String title;
    private String description;
    private String workload;
    private String priority;
    private String status;
    private String statusNote;
    private Long assigneeId;
    private String assigneeName;
    private String assigneeEmail;
    private Long departmentId;
    private String departmentName;
    private Long createdById;
    private String createdByName;
    private LocalDateTime startDate;
    private LocalDateTime deadline;
    private boolean isOverdue;
    private List<TaskSimpleResponse> dependencies;
    private List<UserResponse> followers;
    private int commentCount;
    private int attachmentCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TaskSimpleResponse {
        private Long id;
        private String title;
        private String status;
        private String priority;
    }
}
