package com.hrm.service;
import com.hrm.dto.profile.ProfileChangeRequestResponse;
import com.hrm.dto.profile.EmployeeProfileRequest;
import com.hrm.security.UserPrincipal;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

public interface ProfileChangeRequestService {
    ProfileChangeRequestResponse submit(EmployeeProfileRequest request, List<MultipartFile> evidenceFiles, UserPrincipal currentUser);
    List<ProfileChangeRequestResponse> pending(UserPrincipal currentUser);
    List<ProfileChangeRequestResponse> all(UserPrincipal currentUser);
    ProfileChangeRequestResponse review(Long id, boolean approved, String note, Map<String, Object> editedData, UserPrincipal currentUser);
}
