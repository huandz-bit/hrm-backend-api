package com.hrm.repository; import com.hrm.entity.ChatMessageMention; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ChatMessageMentionRepository extends JpaRepository<ChatMessageMention,Long> { List<ChatMessageMention> findByMessageId(Long messageId); }
