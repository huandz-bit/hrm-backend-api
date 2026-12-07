package com.hrm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "project_members")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectMember {

    @EmbeddedId
    private ProjectMemberId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("projectId")
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "project_role", nullable = false, length = 50)
    @Builder.Default
    private String projectRole = "PROJECT_MEMBER"; // PROJECT_LEADER, PROJECT_MANAGER, PROJECT_MEMBER

    @Column(name = "joined_at")
    private LocalDateTime joinedAt;

    public String getEffectiveProjectRole() {
        if (project.getLeader().getId().equals(user.getId())) return "PROJECT_LEADER";
        if ("PROJECT_LEADER".equalsIgnoreCase(projectRole) || "PROJECT_MEMBER".equalsIgnoreCase(projectRole)) {
            return "MEMBER";
        }
        return projectRole;
    }

    @PrePersist
    protected void onCreate() {
        if (this.joinedAt == null) {
            this.joinedAt = LocalDateTime.now();
        }
    }
}
