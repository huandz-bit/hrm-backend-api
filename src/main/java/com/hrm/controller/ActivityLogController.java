package com.hrm.controller;

import com.hrm.dto.ApiResponse;
import com.hrm.dto.PageResponse;
import com.hrm.dto.activity.ActivityLogResponse;
import com.hrm.service.ActivityLogService;
import com.hrm.security.ProjectAccess;
import com.hrm.security.UserPrincipal;
import com.hrm.exception.BadRequestException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/activity-logs", "/activity-logs"})
@RequiredArgsConstructor
@Validated
@Tag(name = "Activity Logs", description = "Audit trail and activity history for Task and Project")
public class ActivityLogController {

    private final ActivityLogService activityLogService;
    private final ProjectAccess projectAccess;

    @GetMapping
    @Operation(summary = "Get activity logs for an entity (TASK or PROJECT)")
    public ResponseEntity<ApiResponse<?>> getLogs(
            @RequestParam String entityType,
            @RequestParam Long entityId,
            @RequestParam(required = false, defaultValue = "false") boolean paginated,
            @AuthenticationPrincipal UserPrincipal user,
            Pageable pageable) {
        String type = entityType.trim().toUpperCase(java.util.Locale.ROOT);
        switch (type) {
            case "PROJECT" -> projectAccess.requireProject(entityId, user);
            case "TASK" -> projectAccess.requireTask(entityId, user);
            default -> throw new BadRequestException("Loại nhật ký không hợp lệ.");
        }
        if (paginated) {
            Page<ActivityLogResponse> page = activityLogService.getLogsPage(type, entityId, pageable);
            return ResponseEntity.ok(ApiResponse.success("Activity logs retrieved successfully", new PageResponse<>(page)));
        }
        List<ActivityLogResponse> list = activityLogService.getLogs(type, entityId);
        return ResponseEntity.ok(ApiResponse.success("Activity logs retrieved successfully", list));
    }
}
