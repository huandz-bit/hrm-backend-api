package com.hrm.controller;

import com.hrm.dto.ApiResponse;
import com.hrm.dto.profile.EmployeeProfileRequest;
import com.hrm.dto.profile.ProfileChangeRequestResponse;
import com.hrm.security.UserPrincipal;
import com.hrm.service.ProfileChangeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/profile-change-requests", "/profile-change-requests"})
@RequiredArgsConstructor
public class ProfileChangeRequestController {

    private final ProfileChangeRequestService service;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<ProfileChangeRequestResponse>> submitJson(
            @RequestBody EmployeeProfileRequest request,
            @AuthenticationPrincipal UserPrincipal me
    ) {
        return submitResponse(service.submit(request, List.of(), me));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProfileChangeRequestResponse>> submitWithEvidence(
            @RequestPart("payload") EmployeeProfileRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> evidenceFiles,
            @AuthenticationPrincipal UserPrincipal me
    ) {
        return submitResponse(service.submit(request, evidenceFiles, me));
    }

    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<List<ProfileChangeRequestResponse>>> pending(
            @AuthenticationPrincipal UserPrincipal me
    ) {
        return ResponseEntity.ok(ApiResponse.success("Pending requests retrieved", service.pending(me)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProfileChangeRequestResponse>>> all(
            @AuthenticationPrincipal UserPrincipal me
    ) {
        return ResponseEntity.ok(ApiResponse.success("Profile change requests retrieved", service.all(me)));
    }

    @PatchMapping("/{id}/review")
    public ResponseEntity<ApiResponse<ProfileChangeRequestResponse>> review(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal me
    ) {
        boolean approved = Boolean.TRUE.equals(body.get("approved"));
        return ResponseEntity.ok(ApiResponse.success(
                "Request reviewed",
                service.review(
                        id,
                        approved,
                        (String) body.getOrDefault("note", ""),
                        body.get("requestedData") instanceof Map<?, ?> data
                                ? (Map<String, Object>) data
                                : null,
                        me
                )
        ));
    }

    private ResponseEntity<ApiResponse<ProfileChangeRequestResponse>> submitResponse(
            ProfileChangeRequestResponse response
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Yêu cầu chỉnh sửa đã được gửi để phê duyệt.", response));
    }
}
