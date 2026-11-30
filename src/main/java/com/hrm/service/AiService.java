package com.hrm.service;

import com.hrm.dto.ai.ProjectPlanRequest;
import com.hrm.dto.ai.ProjectPlanResponse;
import com.hrm.dto.ai.TaskRecommendationRequest;
import com.hrm.dto.ai.TaskRecommendationResponse;

public interface AiService {

    ProjectPlanResponse generateProjectPlan(ProjectPlanRequest request);

    TaskRecommendationResponse recommendTaskAssignees(TaskRecommendationRequest request);
}
