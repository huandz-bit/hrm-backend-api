package com.hrm.dto.chat; import lombok.*; import java.time.LocalDateTime;
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor public class ChatConversationResponse { private Long id; private String type; private Long projectId; private Long departmentId; private String title; private String subtitle; private LocalDateTime lastMessageAt; private long unreadCount; }
