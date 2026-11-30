package com.hrm.entity;
import jakarta.persistence.*; import lombok.*;
@Entity @Table(name="chat_message_mentions", uniqueConstraints=@UniqueConstraint(columnNames={"message_id","user_id"})) @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChatMessageMention { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="message_id",nullable=false) private ChatMessage message; @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user; }
