package com.hrm.repository; import com.hrm.entity.ChatParticipant; import org.springframework.data.jpa.repository.JpaRepository; import org.springframework.data.jpa.repository.Modifying; import org.springframework.data.jpa.repository.Query; import org.springframework.data.repository.query.Param; import java.util.*;
public interface ChatParticipantRepository extends JpaRepository<ChatParticipant,Long> {
 boolean existsByConversationIdAndUserId(Long conversationId,Long userId);
 List<ChatParticipant> findByConversationId(Long conversationId);
 Optional<ChatParticipant> findByConversationIdAndUserId(Long conversationId,Long userId);
 @Modifying @Query(value="INSERT INTO chat_participants (conversation_id, user_id, joined_at) VALUES (:conversationId, :userId, CURRENT_TIMESTAMP) ON CONFLICT (conversation_id, user_id) DO NOTHING", nativeQuery=true)
 int insertIfAbsent(@Param("conversationId") Long conversationId,@Param("userId") Long userId);
}
