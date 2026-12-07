package com.hrm.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrm.dto.attachment.AttachmentResponse;
import com.hrm.dto.profile.EmployeeProfileDto;
import com.hrm.dto.profile.EmployeeProfileRequest;
import com.hrm.dto.profile.EmployeeProfileResponse;
import com.hrm.dto.profile.ProfileChangeRequestResponse;
import com.hrm.entity.ProfileChangeRequest;
import com.hrm.entity.User;
import com.hrm.exception.BadRequestException;
import com.hrm.exception.ResourceNotFoundException;
import com.hrm.repository.ProfileChangeRequestRepository;
import com.hrm.repository.UserRepository;
import com.hrm.security.UserPrincipal;
import com.hrm.service.AttachmentService;
import com.hrm.service.EmployeeProfileService;
import com.hrm.service.NotificationService;
import com.hrm.service.ProfileChangeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class ProfileChangeRequestServiceImpl implements ProfileChangeRequestService {

    private static final int MAX_EVIDENCE_FILES = 5;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");
    private static final List<String> PROFILE_FIELDS = List.of(
            "phone", "dateOfBirth", "gender", "address", "cccd", "departmentBusiness",
            "skills", "educations", "certifications", "languages", "notes"
    );

    private final ProfileChangeRequestRepository requests;
    private final UserRepository users;
    private final EmployeeProfileService profiles;
    private final NotificationService notifications;
    private final AttachmentService attachments;
    private final ObjectMapper mapper;

    @Override
    public ProfileChangeRequestResponse submit(
            EmployeeProfileRequest request,
            List<MultipartFile> evidenceFiles,
            UserPrincipal current
    ) {
        if (current == null) throw new BadRequestException("Unauthorized");
        if ("ADMIN".equalsIgnoreCase(current.getSystemRole())) {
            throw new BadRequestException("Admin cập nhật trực tiếp hồ sơ nhân sự.");
        }
        validateEvidenceFiles(evidenceFiles);

        User requester = users.findById(current.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        EmployeeProfileResponse profileResponse = profiles.getProfile(current.getId(), current);
        EmployeeProfileDto profile = profileResponse.getProfile() == null
                ? new EmployeeProfileDto()
                : profileResponse.getProfile();
        Map<String, Object> liveData = profileMap(profile);
        Map<String, Object> proposedData = requestMap(request);
        Map<String, Object> changedCurrentData = new LinkedHashMap<>();
        Map<String, Object> changedRequestedData = new LinkedHashMap<>();

        for (String field : PROFILE_FIELDS) {
            Object newValue = proposedData.get(field);
            Object oldValue = liveData.get(field);
            if (!Objects.equals(normalizeForComparison(oldValue), normalizeForComparison(newValue))) {
                changedCurrentData.put(field, oldValue);
                changedRequestedData.put(field, newValue);
            }
        }
        if (changedRequestedData.isEmpty()) {
            throw new BadRequestException("Không có thông tin nào thay đổi để gửi phê duyệt.");
        }

        ProfileChangeRequest saved = requests.save(ProfileChangeRequest.builder()
                .requester(requester)
                .currentData(changedCurrentData)
                .requestedData(changedRequestedData)
                .build());

        if (evidenceFiles != null) {
            for (MultipartFile file : evidenceFiles) {
                if (file != null && !file.isEmpty()) {
                    attachments.uploadFile("PROFILE_CHANGE_REQUEST", saved.getId(), file, current.getId());
                }
            }
        }

        notifyReviewers(requester);
        return map(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProfileChangeRequestResponse> pending(UserPrincipal current) {
        requireHrOrAdmin(current);
        return requests.findByStatusOrderByCreatedAtDesc("PENDING").stream().map(this::map).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProfileChangeRequestResponse> all(UserPrincipal current) {
        requireHrOrAdmin(current);
        return requests.findAllByOrderByCreatedAtDesc().stream().map(this::map).toList();
    }

    @Override
    public ProfileChangeRequestResponse review(
            Long id,
            boolean approved,
            String note,
            Map<String, Object> editedData,
            UserPrincipal current
    ) {
        requireHrOrAdmin(current);
        ProfileChangeRequest change = requests.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Profile change request not found"));
        if (!"PENDING".equals(change.getStatus())) {
            throw new BadRequestException("Yêu cầu đã được xử lý.");
        }

        Map<String, Object> requestedData = new LinkedHashMap<>(change.getRequestedData());
        if (editedData != null) {
            for (Map.Entry<String, Object> entry : editedData.entrySet()) {
                if (!requestedData.containsKey(entry.getKey()) || !PROFILE_FIELDS.contains(entry.getKey())) {
                    throw new BadRequestException("Không thể thêm trường ngoài nội dung yêu cầu.");
                }
                requestedData.put(entry.getKey(), entry.getValue());
            }
        }

        User reviewer = users.findById(current.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (approved) {
            EmployeeProfileResponse currentProfile = profiles.getProfile(change.getRequester().getId(), current);
            EmployeeProfileDto currentDto = currentProfile.getProfile() == null
                    ? new EmployeeProfileDto()
                    : currentProfile.getProfile();
            Map<String, Object> mergedData = profileMap(currentDto);
            requestedData.remove("avatarUrl");
            mergedData.putAll(requestedData);
            EmployeeProfileRequest payload = mapper.convertValue(mergedData, EmployeeProfileRequest.class);
            profiles.updateProfile(change.getRequester().getId(), payload, current);
            change.setRequestedData(requestedData);
        }

        change.setStatus(approved ? "APPROVED" : "REJECTED");
        change.setReviewNote(note);
        change.setReviewedBy(reviewer);
        change.setReviewedAt(java.time.LocalDateTime.now());

        notifications.create(
                change.getRequester().getId(),
                approved ? "PROFILE_APPROVED" : "PROFILE_REJECTED",
                approved ? "Hồ sơ đã được phê duyệt" : "Yêu cầu chỉnh sửa bị từ chối",
                approved
                        ? "Thông tin hồ sơ của bạn đã được cập nhật."
                        : (note == null || note.isBlank() ? "Vui lòng kiểm tra lại thông tin hồ sơ." : note),
                "/profile"
        );
        return map(change);
    }

    private Map<String, Object> profileMap(EmployeeProfileDto profile) {
        Map<String, Object> raw = mapper.convertValue(profile, new TypeReference<>() {});
        Map<String, Object> result = new LinkedHashMap<>();
        PROFILE_FIELDS.forEach(field -> result.put(field, raw.get(field)));
        return result;
    }

    private Map<String, Object> requestMap(EmployeeProfileRequest request) {
        Map<String, Object> raw = mapper.convertValue(request, new TypeReference<>() {});
        Map<String, Object> result = new LinkedHashMap<>();
        PROFILE_FIELDS.forEach(field -> result.put(field, raw.get(field)));
        return result;
    }

    private Object normalizeForComparison(Object value) {
        if (value instanceof String text) {
            return text.isBlank() ? null : text.trim();
        }
        if (value instanceof Collection<?> values) {
            List<Object> normalized = values.stream()
                    .map(this::normalizeForComparison)
                    .filter(Objects::nonNull)
                    .toList();
            return normalized.isEmpty() ? null : normalized;
        }
        if (value instanceof Map<?, ?> values) {
            Map<String, Object> normalized = new TreeMap<>();
            values.forEach((key, item) -> {
                Object normalizedItem = normalizeForComparison(item);
                if (normalizedItem != null) normalized.put(String.valueOf(key), normalizedItem);
            });
            return normalized.isEmpty() ? null : normalized;
        }
        return value;
    }

    private void validateEvidenceFiles(List<MultipartFile> evidenceFiles) {
        if (evidenceFiles == null) return;
        if (evidenceFiles.size() > MAX_EVIDENCE_FILES) {
            throw new BadRequestException("Chỉ được đính kèm tối đa 5 tệp minh chứng.");
        }
        for (MultipartFile file : evidenceFiles) {
            if (file == null || file.isEmpty()) continue;
            if (file.getSize() > MAX_FILE_SIZE) {
                throw new BadRequestException("Mỗi tệp minh chứng không được vượt quá 10 MB.");
            }
            String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
            int dot = filename.lastIndexOf('.');
            String extension = dot >= 0 ? filename.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
            if (!ALLOWED_EXTENSIONS.contains(extension)) {
                throw new BadRequestException("Tệp minh chứng chỉ hỗ trợ PDF, PNG, JPG hoặc JPEG.");
            }
        }
    }

    private void notifyReviewers(User requester) {
        java.util.stream.Stream.concat(
                users.findBySystemRole("ADMIN").stream(),
                users.findBySystemRole("HR").stream()
        ).distinct().forEach(reviewer -> notifications.create(
                reviewer.getId(),
                "PROFILE_APPROVAL",
                "Yêu cầu chỉnh sửa hồ sơ",
                requester.getFullName() + " đã gửi yêu cầu cập nhật hồ sơ.",
                "/members"
        ));
    }

    private void requireHrOrAdmin(UserPrincipal current) {
        if (current == null || !("ADMIN".equalsIgnoreCase(current.getSystemRole())
                || "HR".equalsIgnoreCase(current.getSystemRole()))) {
            throw new AccessDeniedException("Chỉ HR hoặc admin được phê duyệt yêu cầu.");
        }
    }

    private ProfileChangeRequestResponse map(ProfileChangeRequest request) {
        List<AttachmentResponse> evidence = attachments.getAttachments("PROFILE_CHANGE_REQUEST", request.getId());
        return ProfileChangeRequestResponse.builder()
                .id(request.getId())
                .requesterId(request.getRequester().getId())
                .requesterName(request.getRequester().getFullName())
                .requesterEmail(request.getRequester().getEmail())
                .requesterDepartmentName(request.getRequester().getDepartment() != null
                        ? request.getRequester().getDepartment().getName()
                        : null)
                .status(request.getStatus())
                .currentData(request.getCurrentData())
                .requestedData(request.getRequestedData())
                .evidenceFiles(evidence)
                .reviewNote(request.getReviewNote())
                .createdAt(request.getCreatedAt())
                .reviewedAt(request.getReviewedAt())
                .build();
    }
}
