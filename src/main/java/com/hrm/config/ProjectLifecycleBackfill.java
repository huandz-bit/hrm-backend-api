package com.hrm.config;

import com.hrm.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Slf4j
@RequiredArgsConstructor
public class ProjectLifecycleBackfill implements ApplicationRunner {
    private final ProjectRepository projectRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int updated = projectRepository.reconcileLegacyPlanningProjects();
        if (updated > 0) {
            log.info("Updated the project stage for {} existing projects with work already started.", updated);
        }
    }
}
