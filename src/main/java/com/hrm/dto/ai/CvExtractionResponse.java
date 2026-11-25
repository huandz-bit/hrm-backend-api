package com.hrm.dto.ai;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class CvExtractionResponse {
    private String extractedName;
    private String extractedEmail;
    private String phone;
    private String dateOfBirth;
    private String gender;
    private String address;
    private String cccd;
    private List<Object> skills;
    private List<Object> educations;
    private List<Object> certifications;
    private List<Object> languages;
    private String professionalSummary;
    private Integer experienceYears;
    private List<Object> workExperience;
    private List<Object> projects;
    private Map<String, Object> notes;
}
