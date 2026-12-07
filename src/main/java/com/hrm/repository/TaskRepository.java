package com.hrm.repository;

import com.hrm.entity.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByProjectId(Long projectId);

    Page<Task> findByProjectId(Long projectId, Pageable pageable);

    List<Task> findByProjectIdAndStatus(Long projectId, String status);
    Page<Task> findByProjectIdAndStatus(Long projectId, String status, Pageable pageable);

    List<Task> findByAssigneeId(Long assigneeId);

    List<Task> findByAssigneeIdAndStatusNotIn(Long assigneeId, List<String> statuses);

    List<Task> findByAssigneeIdAndStatusNotIn(Long assigneeId, List<String> statuses, org.springframework.data.domain.Sort sort);

    @Query("""
            SELECT t FROM Task t WHERE t.assignee.id = :userId
              AND (:admin = true OR t.project.leader.id = :userId OR EXISTS (
                  SELECT m FROM ProjectMember m WHERE m.project = t.project AND m.user.id = :userId))
            """)
    Page<Task> findAssignedTasksInScope(@Param("userId") Long userId, @Param("admin") boolean admin, Pageable pageable);

    @Query("SELECT t.project.id FROM Task t WHERE t.id = :taskId")
    java.util.Optional<Long> findProjectIdByTaskId(@Param("taskId") Long taskId);

    List<Task> findByCreatedById(Long createdById);

    @Query("""
            SELECT t FROM Task t JOIN t.followers f WHERE f.id = :userId
              AND (:admin = true OR t.project.leader.id = :userId OR EXISTS (
                  SELECT m FROM ProjectMember m WHERE m.project = t.project AND m.user.id = :userId))
            """)
    List<Task> findFollowedTasksInScope(@Param("userId") Long userId, @Param("admin") boolean admin);

    long countByProjectId(Long projectId);

    long countByProjectIdAndStatus(Long projectId, String status);
    boolean existsByProjectIdAndStatusIn(Long projectId, List<String> statuses);

    long countByStatus(String status);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.deadline < :now AND t.status != 'COMPLETED' AND t.status != 'CANCELLED'")
    long countOverdueTasks(@Param("now") LocalDateTime now);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.project.id = :projectId AND t.deadline < :now AND t.status != 'COMPLETED' AND t.status != 'CANCELLED'")
    long countOverdueTasksByProject(@Param("projectId") Long projectId, @Param("now") LocalDateTime now);

    @Query("SELECT t FROM Task t WHERE t.project.id = :projectId AND t.status != 'COMPLETED' AND t.status != 'CANCELLED'")
    List<Task> findIncompleteTasksByProject(@Param("projectId") Long projectId);
}
