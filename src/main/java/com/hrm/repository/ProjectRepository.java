package com.hrm.repository;

import com.hrm.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByStatus(String status);

    List<Project> findByLeaderId(Long leaderId);

    List<Project> findByCreatedById(Long createdById);

    @Query("SELECT p FROM Project p WHERE p.leader.id = :userId OR EXISTS (SELECT m FROM ProjectMember m WHERE m.project = p AND m.user.id = :userId)")
    List<Project> findProjectsByMemberUserId(@Param("userId") Long userId);

    @Query("SELECT p FROM Project p WHERE p.leader.id = :userId OR EXISTS (SELECT m FROM ProjectMember m WHERE m.project = p AND m.user.id = :userId)")
    Page<Project> findProjectsByMemberUserId(@Param("userId") Long userId, Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Project p WHERE p.id = :id")
    java.util.Optional<Project> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query("""
            UPDATE Project p SET p.status = 'ACTIVE'
            WHERE p.status = 'PLANNING' AND EXISTS (
                SELECT t.id FROM Task t WHERE t.project = p
                  AND t.status IN ('IN_PROGRESS', 'REVIEW', 'COMPLETED')
            )
            """)
    int reconcileLegacyPlanningProjects();

    boolean existsByIdAndLeaderId(Long id, Long leaderId);
    boolean existsByName(String name);
}
