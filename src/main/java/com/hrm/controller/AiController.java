package com.hrm.controller;

import com.hrm.dto.ApiResponse;
import com.hrm.dto.ai.ProjectPlanRequest;
import com.hrm.dto.ai.ProjectPlanResponse;
import com.hrm.dto.ai.CvExtractionResponse;
import com.hrm.dto.ai.CvExtractionTextRequest;
import com.hrm.dto.ai.TaskRecommendationRequest;
import com.hrm.dto.ai.TaskRecommendationResponse;
import com.hrm.service.AiService;
import com.hrm.service.CvExtractionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping({"/api/ai", "/ai"})
@RequiredArgsConstructor
@Validated
@Tag(name = "AI Assistance", description = "AI-powered automation and smart project planning APIs")
public class AiController {

    private final AiService aiService;
    private final CvExtractionService cvExtractionService;

    @PostMapping("/task-recommendations")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Recommend employees for a task", description = "Extract task criteria with Claude and rank candidates using internal profiles and current task load")
    public ResponseEntity<ApiResponse<TaskRecommendationResponse>> recommendTaskAssignees(
            @Valid @RequestBody TaskRecommendationRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Task assignee recommendations generated", aiService.recommendTaskAssignees(request)));
    }

    @PostMapping(value = "/cv-extract", consumes = "application/json")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    @Operation(summary = "Extract employee profile data from CV text")
    public ResponseEntity<ApiResponse<CvExtractionResponse>> extractCv(@Valid @RequestBody CvExtractionTextRequest request) {
        return ResponseEntity.ok(ApiResponse.success("CV đã được số hóa. Vui lòng rà soát trước khi lưu.", cvExtractionService.extract(request.getText())));
    }

    @PostMapping("/project-plan")
    @Operation(summary = "Generate AI Project Plan", description = "Automatically generates breakdown phases, suggested tasks, dependency graph, and risk assessments for a project")
    public ResponseEntity<ApiResponse<ProjectPlanResponse>> generateProjectPlan(
            @Valid @RequestBody ProjectPlanRequest request) {
        ProjectPlanResponse response = aiService.generateProjectPlan(request);
        return ResponseEntity.ok(ApiResponse.success("AI project plan generated successfully", response));
    }
}
