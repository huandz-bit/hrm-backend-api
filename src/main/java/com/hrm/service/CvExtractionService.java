package com.hrm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrm.dto.ai.CvExtractionResponse;
import com.hrm.repository.CvDigitizationDailyUsageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
public class CvExtractionService {
    private final ObjectMapper mapper;
    private final CvDigitizationDailyUsageRepository dailyUsageRepository;
    private final RestTemplate restTemplate = createRestTemplate();

    @Value("${gemini.api-key:}") private String apiKey;
    @Value("${gemini.model:gemini-3.5-flash-lite}") private String model;
    @Value("${gemini.daily-limit:20}") private int dailyLimit;

    public CvExtractionResponse extract(MultipartFile file) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Backend chưa được cấu hình GEMINI_API_KEY.");
        }
        String mime = file.getContentType();
        if (mime == null || !(mime.equals("application/pdf") || mime.equals("image/png") || mime.equals("image/jpeg"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ hỗ trợ CV định dạng PDF, PNG hoặc JPG/JPEG.");
        }
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (dailyUsageRepository.tryConsumeDailyRequest(today, dailyLimit) == 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Đã hết " + dailyLimit + " lượt số hóa CV hôm nay. Hạn mức được làm mới lúc 00:00 giờ Việt Nam.");
        }
        try {
            String prompt = "Bạn đang đọc CV để điền vào hồ sơ nhân sự. Đọc tất cả các trang, kể cả nội dung ở nhiều cột/bảng. Chỉ lấy thông tin thể hiện trong CV; không suy đoán, không tự bổ sung, không biến mô tả công việc thành kỹ năng. Giữ nguyên tên riêng và nội dung tiếng Việt. Nếu một trường không thấy rõ hoặc không có, trả chuỗi rỗng; danh sách không có dữ liệu trả mảng rỗng.\n\n"
                    + "Ánh xạ chính xác: thông tin liên hệ vào phone, dateOfBirth, gender, address, cccd; skills là từng kỹ năng với name và level; educations là từng bằng cấp với school, major, degree, startYear, endYear; certifications là từng chứng chỉ với name, issuer, issuedDate, expirationDate; languages là từng ngôn ngữ với name và level; professionalSummary là phần giới thiệu/tóm tắt nghề nghiệp; experienceYears chỉ lấy số năm nếu CV nêu rõ, nếu chỉ có mốc thời gian thì không tự tính; workExperience là từng công việc với company, position, description, startDate, endDate; projects là từng dự án cá nhân/nghề nghiệp với title, description, technologies, url. Mục tiêu nghề nghiệp, thông tin bổ sung và sở thích chỉ đặt trong notes tương ứng.\n\n"
                    + "Không gộp các công ty/dự án khác nhau. Không coi chức danh, nhiệm vụ hay công nghệ trong dự án là kỹ năng trừ khi CV cũng liệt kê rõ trong mục kỹ năng. Ngày sinh chỉ chuẩn hóa YYYY-MM-DD khi ngày, tháng, năm đều có trong CV; các ngày khác giữ nguyên cách viết. extractedName và extractedEmail chỉ dùng để HR đối chiếu tài khoản, không phải dữ liệu cập nhật tài khoản.";
            Map<String, Object> skillSchema = objectSchema("name", "level");
            Map<String, Object> educationSchema = objectSchema("school", "major", "degree", "startYear", "endYear");
            Map<String, Object> certificationSchema = objectSchema("name", "issuer", "issuedDate", "expirationDate");
            Map<String, Object> languageSchema = objectSchema("name", "level");
            Map<String, Object> experienceSchema = objectSchema("company", "position", "description", "startDate", "endDate");
            Map<String, Object> projectSchema = objectSchema("title", "description", "technologies", "url");
            Map<String, Object> schema = Map.of(
                    "type", "OBJECT",
                    "properties", Map.ofEntries(
                            Map.entry("extractedName", Map.of("type", "STRING")), Map.entry("extractedEmail", Map.of("type", "STRING")),
                            Map.entry("phone", Map.of("type", "STRING")), Map.entry("dateOfBirth", Map.of("type", "STRING")),
                            Map.entry("gender", Map.of("type", "STRING")), Map.entry("address", Map.of("type", "STRING")),
                            Map.entry("cccd", Map.of("type", "STRING")), Map.entry("skills", arraySchema(skillSchema)),
                            Map.entry("educations", arraySchema(educationSchema)),
                            Map.entry("certifications", arraySchema(certificationSchema)),
                            Map.entry("languages", arraySchema(languageSchema)),
                            Map.entry("professionalSummary", Map.of("type", "STRING")), Map.entry("experienceYears", Map.of("type", "INTEGER")),
                            Map.entry("workExperience", arraySchema(experienceSchema)),
                            Map.entry("projects", arraySchema(projectSchema)),
                            Map.entry("notes", Map.of("type", "OBJECT", "properties", Map.ofEntries(
                                    Map.entry("careerObjective", Map.of("type", "STRING")),
                                    Map.entry("additionalInfo", Map.of("type", "STRING")),
                                    Map.entry("hobbies", Map.of("type", "STRING")))))));
            Map<String, Object> request = Map.of(
                    "contents", List.of(Map.of("parts", List.of(
                            Map.of("text", prompt),
                            Map.of("inline_data", Map.of("mime_type", mime, "data", Base64.getEncoder().encodeToString(file.getBytes())))))),
                    "generationConfig", Map.of("responseMimeType", "application/json", "responseSchema", schema));
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-goog-api-key", apiKey);
            ResponseEntity<JsonNode> response = restTemplate.exchange(
                    "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent", HttpMethod.POST,
                    new HttpEntity<>(request, headers), JsonNode.class, model);
            if (response == null || response.getBody() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini không trả về nội dung.");
            }
            JsonNode text = response.getBody().path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (!text.isTextual()) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini không trả về dữ liệu CV hợp lệ.");
            return mapper.readValue(text.asText(), CvExtractionResponse.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 503) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Gemini đang quá tải. Lượt này không được tự gửi lại để tránh dùng thêm quota; hãy thử lại sau ít phút.");
            }
            String detail = "";
            try {
                detail = mapper.readTree(ex.getResponseBodyAsString()).path("error").path("message").asText("");
            } catch (Exception ignored) { }
            if (detail.length() > 240) detail = detail.substring(0, 240);
            String reason = detail.isBlank() ? "Kiểm tra tên model và trạng thái API key/project." : detail;
            HttpStatus status = ex.getStatusCode().value() == 429 ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_GATEWAY;
            String prefix = ex.getStatusCode().value() == 429
                    ? "Project/model Gemini đã chạm quota (RPM, TPM hoặc RPD)"
                    : "Gemini từ chối xử lý CV (HTTP " + ex.getStatusCode().value() + ")";
            throw new ResponseStatusException(status, prefix + ": " + reason);
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "Gemini phản hồi quá lâu. Lượt này đã được tính vào hạn mức hôm nay; thử lại sau ít phút.");
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Không thể trích xuất CV. Hãy kiểm tra tệp và thử lại.");
        }
    }

    private Map<String, Object> objectSchema(String... fields) {
        Map<String, Object> properties = new java.util.LinkedHashMap<>();
        for (String field : fields) {
            properties.put(field, Map.of("type", "STRING", "description", "Giá trị " + field + " trích nguyên văn hoặc chuẩn hóa nhẹ từ CV; không có thì để chuỗi rỗng."));
        }
        return Map.of("type", "OBJECT", "properties", properties);
    }

    private Map<String, Object> arraySchema(Map<String, Object> itemSchema) {
        return Map.of("type", "ARRAY", "items", itemSchema);
    }

    private static RestTemplate createRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(90));
        return new RestTemplate(factory);
    }
}
