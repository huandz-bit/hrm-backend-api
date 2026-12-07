package com.hrm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrm.entity.EmployeeProfile;
import com.hrm.service.impl.ProfileVectorService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProfileVectorEvidenceTest {
    @Test
    void onlyProfessionalFieldsEnterClaudeEvidence() {
        var service = new ProfileVectorService(null, null, new ObjectMapper());
        var profile = EmployeeProfile.builder()
                .userId(789012L)
                .phone("0900123456")
                .cccd("012345678901")
                .departmentBusiness("Kiểm nhận kho")
                .skills(List.of(
                        Map.of("name", "Kiểm kê kho", "source", "department_mapping"),
                        Map.of("name", "Kỹ năng demo", "isDemo", true),
                        Map.of("name", "Kỹ năng chưa xác minh", "verified", false)))
                .notes(Map.of("additionalInfo", "private@example.com",
                        "workExperience", List.of(Map.of("position", "Nhân viên kho"))))
                .build();

        String evidence = service.explanationEvidence(profile);
        assertTrue(evidence.contains("Kiểm kê kho"));
        assertFalse(evidence.contains("Nhân viên kho"));
        assertFalse(evidence.contains("private@example.com"));
        assertFalse(evidence.contains("0900123456"));
        assertFalse(evidence.contains("012345678901"));
        assertFalse(evidence.contains("789012"));
        assertFalse(evidence.contains("Kỹ năng demo"));
        assertFalse(evidence.contains("Kỹ năng chưa xác minh"));
        assertTrue(service.professionalText(profile).contains("Kiểm nhận kho"));
    }
}
