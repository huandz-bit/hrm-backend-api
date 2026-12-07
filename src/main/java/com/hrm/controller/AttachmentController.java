package com.hrm.controller;

import com.hrm.dto.ApiResponse;
import com.hrm.dto.attachment.AttachmentResponse;
import com.hrm.security.UserPrincipal;
import com.hrm.security.ProjectAccess;
import com.hrm.service.AttachmentService;
import com.hrm.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping({"/api/attachments", "/attachments"})
@RequiredArgsConstructor
@Validated
@Tag(name = "Attachments", description = "File Upload and Attachment management APIs for Task and Project")
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final ChatService chatService;
    private final ProjectAccess projectAccess;

    @GetMapping
    @Operation(summary = "Get attachments for an entity (TASK or PROJECT)")
    public ResponseEntity<ApiResponse<List<AttachmentResponse>>> getAttachments(
            @RequestParam String entityType,
            @RequestParam Long entityId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        requireProjectFileAccess(entityType, entityId, userPrincipal);
        List<AttachmentResponse> list = attachmentService.getAttachments(entityType, entityId);
        if ("PROFILE_CHANGE_REQUEST".equalsIgnoreCase(entityType)) {
            requireEvidenceAccess(list, userPrincipal);
        }
        if ("CHAT_MESSAGE".equalsIgnoreCase(entityType) && (userPrincipal == null || !chatService.canAccessMessage(entityId, userPrincipal.getId()))) throw new AccessDeniedException("You cannot access these chat files.");
        return ResponseEntity.ok(ApiResponse.success("Attachments retrieved successfully", list));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload file attachment to Task or Project")
    public ResponseEntity<ApiResponse<AttachmentResponse>> uploadFile(
            @RequestParam String entityType,
            @RequestParam Long entityId,
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if ("PROFILE_CHANGE_REQUEST".equalsIgnoreCase(entityType)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Attach evidence through the profile change request form."
            );
        }
        Long currentUserId = userPrincipal != null ? userPrincipal.getId() : 1L;
        requireProjectFileAccess(entityType, entityId, userPrincipal);
        AttachmentResponse response = attachmentService.uploadFile(entityType, entityId, file, currentUserId);
        return ResponseEntity.ok(ApiResponse.success("File uploaded successfully", response));
    }

    @GetMapping("/download/{id}")
    @Operation(summary = "Download file attachment by ID")
    public ResponseEntity<Resource> downloadFile(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        AttachmentResponse metadata = attachmentService.getAttachmentById(id);
        requireProjectFileAccess(metadata.getEntityType(), metadata.getEntityId(), userPrincipal);
        if ("PROFILE_CHANGE_REQUEST".equalsIgnoreCase(metadata.getEntityType())) {
            requireEvidenceAccess(List.of(metadata), userPrincipal);
        }
        if ("CHAT_MESSAGE".equalsIgnoreCase(metadata.getEntityType()) && (userPrincipal == null || !chatService.canAccessMessage(metadata.getEntityId(), userPrincipal.getId()))) throw new AccessDeniedException("You cannot access this chat file.");
        Resource resource = attachmentService.downloadFile(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete attachment")
    public ResponseEntity<ApiResponse<Void>> deleteAttachment(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        AttachmentResponse metadata = attachmentService.getAttachmentById(id);
        requireProjectFileAccess(metadata.getEntityType(), metadata.getEntityId(), userPrincipal);
        if ("PROFILE_CHANGE_REQUEST".equalsIgnoreCase(metadata.getEntityType())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "Evidence files on submitted profile requests cannot be deleted."
            );
        }
        Long currentUserId = userPrincipal != null ? userPrincipal.getId() : 1L;
        if (isProjectFile(metadata.getEntityType()) && !projectAccess.isAdmin(userPrincipal)
                && !userPrincipal.getId().equals(metadata.getUploadedById())) {
            throw new AccessDeniedException("Bạn chỉ được xóa tệp do mình tải lên.");
        }
        attachmentService.deleteAttachment(id, currentUserId);
        return ResponseEntity.ok(ApiResponse.success("Attachment deleted successfully", null));
    }

    private boolean isProjectFile(String entityType) {
        return "PROJECT".equalsIgnoreCase(entityType) || "TASK".equalsIgnoreCase(entityType);
    }

    private void requireProjectFileAccess(String entityType, Long entityId, UserPrincipal user) {
        if ("PROJECT".equalsIgnoreCase(entityType)) projectAccess.requireProject(entityId, user);
        if ("TASK".equalsIgnoreCase(entityType)) projectAccess.requireTask(entityId, user);
    }

    private void requireEvidenceAccess(List<AttachmentResponse> evidence, UserPrincipal userPrincipal) {
        if (userPrincipal == null) throw new AccessDeniedException("Authentication required.");
        boolean reviewer = "ADMIN".equalsIgnoreCase(userPrincipal.getSystemRole())
                || "HR".equalsIgnoreCase(userPrincipal.getSystemRole());
        boolean owner = evidence.stream().allMatch(file ->
                userPrincipal.getId().equals(file.getUploadedById()));
        if (!reviewer && !owner) throw new AccessDeniedException("You cannot access this evidence.");
    }
}
