package com.hrm.entity;
import jakarta.persistence.*; import lombok.*; import java.time.LocalDateTime;
@Entity @Table(name="chat_conversations") @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChatConversation { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(nullable=false,length=20) private String type; @Column(name="project_id", unique=true) private Long projectId; @Column(name="department_id", unique=true) private Long departmentId; @Column(length=255) private String title; @Column(name="created_at", updatable=false) private LocalDateTime createdAt; @PrePersist void onCreate(){createdAt=LocalDateTime.now();} }
