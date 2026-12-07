package com.hrm.dto.ai;

import lombok.*;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaskRecommendationResponse {
    private TaskCriteriaResponse criteria;
    private List<Candidate> candidates;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Candidate {
        private Long userId;
        private String fullName;
        private String email;
        private String departmentName;
        private int score;
        private List<String> reasons;
        private String reasonSource;
        private List<String> missingInformation;
        private int openTasks;
        private int currentLoadUnits;
        private int capacityUnits;
        private int projectedLoadUnits;
        private boolean exceedsCapacity;
    }
}
