package com.hrm.dto.ai;

import lombok.*;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaskCriteriaResponse {
    private List<String> requiredSkills;
    private List<String> preferredSkills;
    private List<String> relatedExperience;
    private List<String> languages;
    private String expectedLevel;
    private boolean needsConfirmation;
    private List<String> confirmationReasons;
}
