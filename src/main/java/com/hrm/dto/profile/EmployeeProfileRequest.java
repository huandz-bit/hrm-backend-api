package com.hrm.dto.profile;

import lombok.*;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeProfileRequest {

    private String avatarUrl;

    private String phone;

    private LocalDate dateOfBirth;

    private String gender;

    private String address;

    private String cccd;

    @Size(max = 255, message = "Department business must not exceed 255 characters")
    private String departmentBusiness;

    private List<Object> skills;

    private List<Object> educations;

    private List<Object> certifications;

    private List<Object> languages;

    private Map<String, Object> notes;
}
