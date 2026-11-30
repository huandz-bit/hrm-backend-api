package com.hrm.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class TaskRecommendationRequest {
    @NotNull @Positive
    private Long projectId;
    @NotBlank @Size(max = 255)
    private String title;
    @Size(max = 2000)
    private String description;
    private String workload;
}
