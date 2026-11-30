package com.hrm.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CvExtractionTextRequest {
    @NotBlank(message = "Nội dung CV không được để trống.")
    @Size(max = 18000, message = "Nội dung CV vượt giới hạn 18000 ký tự.")
    private String text;
}
