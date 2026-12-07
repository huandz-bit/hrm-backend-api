package com.hrm.repository;
import com.hrm.entity.ChatConversation; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.util.*;
public interface ChatConversationRepository extends JpaRepository<ChatConversation,Long> {
 Optional<ChatConversation> findByProjectId(Long projectId);
 Optional<ChatConversation> findByDepartmentId(Long departmentId);
 @Modifying @Query(value="INSERT INTO chat_conversations (type, department_id, title, created_at) VALUES ('DEPARTMENT', :departmentId, :title, CURRENT_TIMESTAMP) ON CONFLICT (department_id) DO NOTHING", nativeQuery=true)
 int insertDepartmentIfAbsent(@Param("departmentId") Long departmentId,@Param("title") String title);
 @Query("select c from ChatConversation c join ChatParticipant p on p.conversation=c where p.user.id=:userId order by c.id desc") List<ChatConversation> findForUser(@Param("userId") Long userId);
}
