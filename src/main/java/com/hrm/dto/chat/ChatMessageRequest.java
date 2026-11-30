package com.hrm.dto.chat; import jakarta.validation.constraints.Size; import lombok.*;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor public class ChatMessageRequest { @Size(max=5000) private String content; private java.util.List<Long> mentionedUserIds; }
