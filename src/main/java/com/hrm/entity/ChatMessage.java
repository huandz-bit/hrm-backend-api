package com.hrm.entity;
import jakarta.persistence.*; import lombok.*; import java.time.LocalDateTime;
@Entity @Table(name="chat_messages") @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChatMessage { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="conversation_id",nullable=false) private ChatConversation conversation; @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="sender_id",nullable=false) private User sender; @Column(columnDefinition="TEXT") private String content; @Column(name="created_at",updatable=false) private LocalDateTime createdAt; @PrePersist void onCreate(){createdAt=LocalDateTime.now();} }
