# Enterprise Work & Project Management Backend (Team - Project - Task)

Hệ thống Backend REST API phục vụ nền tảng Quản lý Công việc & Dự án Doanh nghiệp 3 tầng (**Team – Project – Task**) với đầy đủ các API dành cho Frontend: **Xác thực, Dashboard, Phòng ban, Người dùng, Dự án, Thành viên dự án, Công việc (Task), Đánh giá Nhân sự (HR Scorecards), Cấu hình Email, và Trí tuệ nhân tạo (AI)**.

> 💡 **Lưu ý định tuyến cho Frontend**: Tất cả các API đều hỗ trợ song song 2 định dạng đường dẫn:
> - Có tiền tố: `/api/...` (ví dụ: `/api/auth/login`, `/api/tasks`, `/api/hr/scorecards`)
> - Không có tiền tố: `/...` (ví dụ: `/auth/login`, `/tasks`, `/hr/scorecards`)

---

## 🛠 Công Nghệ Sử Dụng

- **Ngôn ngữ**: Java 17
- **Framework**: Spring Boot 3.2.5
- **Cơ sở dữ liệu**: PostgreSQL
- **ORM / Database**: Spring Data JPA / Hibernate
- **Bảo mật**: Spring Security 6 + JWT (jjwt 0.12.5)
- **Tài liệu API**: OpenAPI 3 / Swagger UI (`springdoc-openapi`)
- **Khác**: Lombok, BCrypt Password Hashing, CORS Enabled cho mọi domain FE

---

## 🚀 Hướng Dẫn Khởi Chạy

### 1. Cơ sở dữ liệu PostgreSQL
Tạo cơ sở dữ liệu `hrm_db`:
```sql
CREATE DATABASE hrm_db;
```
*(Cấu hình kết nối tại `src/main/resources/application.yml`)*

### 2. Chạy ứng dụng
Mở project bằng IntelliJ IDEA / Eclipse hoặc chạy terminal:
```bash
mvn clean spring-boot:run
```

Hệ thống cập nhật cấu trúc bảng khi khởi động theo cấu hình JPA. Khởi tạo dữ liệu mẫu tự động đang tắt. Hãy đăng nhập bằng tài khoản đã được cấp trong cơ sở dữ liệu đang sử dụng.

### 3. Swagger UI
👉 **[http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)**
👉 OpenAPI JSON: `http://localhost:8080/api-docs`

---

## 📡 Danh Sách Các REST APIs Chi Tiết Cho Frontend

### 1. Xác thực (Authentication)
| Method | Endpoint | Mô tả | Yêu cầu Auth |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/login` hoặc `/api/auth/login` | Đăng nhập lấy Bearer JWT token | ❌ Không |
| `GET` | `/auth/me` hoặc `/api/auth/me` | Lấy thông tin user hiện tại đang đăng nhập |  Có |

**Response Đăng nhập mẫu:**
```json
{
  "success": true,
  "message": "Login successful",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "userId": 1,
    "fullName": "Admin Hệ Thống",
    "email": "admin@hrm.com",
    "systemRole": "ADMIN",
    "departmentId": 1
  }
}
```

> **Header gửi từ Frontend**: `Authorization: Bearer <token>`

---

### 2. Thống Kê & Báo Cáo (Dashboard)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/dashboard/overview` | Tổng quan số task theo trạng thái, task quá hạn, số dự án active/completed |
| `GET` | `/dashboard/department-workload` | Báo cáo chi tiết tải công việc theo từng phòng ban và từng nhân viên |

---

### 3. Quản Lý Phòng Ban (Departments / Teams)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/departments?all=true&page=0&size=1000&sort=id,desc` | Danh sách phòng ban (lấy hết hoặc phân trang) |
| `GET` | `/departments/{id}` | Lấy chi tiết phòng ban |
| `POST` | `/departments` | Tạo phòng ban mới (`name`, `description`, `managerId`) |
| `PUT` | `/departments/{id}` | Cập nhật phòng ban & đổi trưởng phòng |
| `DELETE` | `/departments/{id}` | Xóa phòng ban |

---

### 4. Quản Lý Người Dùng & Nhân Sự (Users)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/users?page=0&size=1000&sort=id,desc` | Danh sách nhân sự / người dùng |
| `GET` | `/users/{id}` | Chi tiết người dùng |
| `POST` | `/users` | Thêm tài khoản nhân sự mới |
| `PUT` | `/users/{id}` | Cập nhật thông tin nhân sự |
| `DELETE` | `/users/{id}` | Vô hiệu hóa tài khoản (`status: INACTIVE`) |

---

### 5. Quản Lý Dự Án (Projects)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/projects?page=0&size=1000&sort=id,desc` | Lấy danh sách dự án (kèm % tiến độ, tổng số task) |
| `GET` | `/projects?myProjects=true` | Lấy danh sách dự án mà user hiện tại đang tham gia |
| `GET` | `/projects/{id}` | Chi tiết dự án |
| `POST` | `/projects` | Tạo dự án mới (người tạo tự động làm Leader) |
| `PUT` | `/projects/{id}` | Cập nhật thông tin dự án |
| `PATCH` | `/projects/{id}/close` | Đóng dự án (kiểm tra không còn task chưa xong) |
| `DELETE` | `/projects/{id}` | Hủy dự án (`status: CANCELLED`) |

---

### 6. Thành Viên Dự Án (Project Members)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/projects/{projectId}/members` | Lấy danh sách thành viên dự án |
| `POST` | `/projects/{projectId}/members` | Thêm thành viên vào dự án (`userId`, `projectRole`) |
| `PUT` | `/projects/{projectId}/members/{userId}?projectRole={role}` | Cập nhật vai trò thành viên |
| `DELETE` | `/projects/{projectId}/members/{userId}` | Xóa thành viên khỏi dự án |

---

### 7. Quản Lý Công Việc (Tasks)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/tasks?projectId={projectId}&status={status?}&listOnly=true&page=0&size=1000&sort=id,desc` | Lấy danh sách task của dự án (hỗ trợ Kanban board hoặc dạng bảng) |
| `GET` | `/tasks/my-tasks` | Lấy các task được giao cho user hiện tại |
| `GET` | `/tasks/my-following` | Lấy các task user hiện tại đang follow |
| `GET` | `/tasks/{id}` | Chi tiết task (kèm assignee, dependencies, followers) |
| `POST` | `/tasks` | Tạo task mới (chống giao chéo ban cho Project Manager) |
| `PUT` | `/tasks/{id}` | Cập nhật thông tin task |
| `PATCH` | `/tasks/{taskId}/assign` | Giao hoặc chuyển giao task cho nhân viên khác |
| `PATCH` | `/tasks/{taskId}/status` | Cập nhật trạng thái task (`TODO`, `IN_PROGRESS`, `REVIEW`, `COMPLETED`) |
| `POST` | `/tasks/{id}/followers/{userId}` | Thêm follower cho task |
| `DELETE` | `/tasks/{id}/followers/{userId}` | Xóa follower khỏi task |
| `POST` | `/tasks/{id}/dependencies/{dependsOnTaskId}` | Gán task phụ thuộc |
| `DELETE` | `/tasks/{id}/dependencies/{dependsOnTaskId}` | Xóa task phụ thuộc |
| `DELETE` | `/tasks/{id}` | Xóa task |

---

### 8. Đánh Giá Nhân Sự (HR Scorecards)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/hr/scorecards` hoặc `/api/hr/scorecards` | Lấy bảng đánh giá hiệu suất nhân sự (tổng task, tỉ lệ hoàn thành, task quá hạn, điểm hiệu năng, danh hiệu/badges) |
| `GET` | `/hr/scorecards?departmentId={id}` | Lọc đánh giá theo phòng ban |

**Dữ liệu trả về mẫu:**
```json
{
  "success": true,
  "message": "HR scorecards retrieved successfully",
  "data": [
    {
      "userId": 4,
      "fullName": "Lê Văn Cường (Senior Dev)",
      "email": "dev1@hrm.com",
      "departmentId": 1,
      "departmentName": "Phòng Công nghệ Thông tin",
      "systemRole": "EMPLOYEE",
      "totalAssignedTasks": 4,
      "completedTasks": 3,
      "inProgressTasks": 1,
      "overdueTasks": 0,
      "completionRate": 75.0,
      "performanceScore": 87.5,
      "skillsOrBadges": ["On-Time Delivery", "Key Contributor"]
    }
  ]
}
```

---

### 9. Cấu Hình Email (Email Configuration)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/email-config` hoặc `/api/email-config` | Lấy cấu hình SMTP email của hệ thống |
| `PUT` | `/email-config` hoặc `/api/email-config` | Cập nhật cấu hình SMTP email & cài đặt nhắc việc |

**Body cập nhật mẫu (`PUT /email-config`):**
```json
{
  "smtpHost": "smtp.gmail.com",
  "smtpPort": 587,
  "senderEmail": "notifications@hrm-enterprise.com",
  "senderName": "HRM System Notification",
  "username": "notifications@hrm-enterprise.com",
  "password": "app-password-here",
  "enableSsl": false,
  "enableTls": true,
  "taskNotificationEnabled": true,
  "deadlineReminderEnabled": true
}
```

---

### 10. Trí Tuệ Nhân Tạo (AI Project Planning)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `POST` | `/ai/project-plan` hoặc `/api/ai/project-plan` | Phân tích tự động & lập kế hoạch dự án chi tiết bằng AI |

**Body yêu cầu mẫu (`POST /ai/project-plan`):**
```json
{
  "projectName": "Xây dựng cổng thanh toán điện tử",
  "description": "Tích hợp cổng thanh toán VNPay và Momo cho ứng dụng thương mại điện tử",
  "estimatedDurationDays": 45,
  "availableRoles": ["Project Leader", "Backend Developer", "Frontend Developer", "QA Engineer"]
}
```

**Dữ liệu AI sinh ra trả về:**
- `phases`: Các giai đoạn (Khảo sát, Phát triển, Testing, Triển khai) kèm số ngày.
- `suggestedTasks`: Danh sách các đầu việc gợi ý kèm độ ưu tiên, vai trò thực hiện và quan hệ phụ thuộc.
- `potentialRisks`: Đánh giá các rủi ro tiềm ẩn của dự án.
- `recommendedRoles`: Đề xuất nhân sự cho dự án.

---

### 11. Thảo Luận & Tệp Đính Kèm (Comments & Attachments)
| Method | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/tasks/{taskId}/comments` | Danh sách bình luận trong task |
| `POST` | `/tasks/{taskId}/comments` | Thêm bình luận |
| `DELETE` | `/tasks/{taskId}/comments/{commentId}` | Xóa bình luận |
| `GET` | `/attachments?entityType=TASK&entityId={id}` | Danh sách tệp đính kèm |
| `POST` | `/attachments/upload` (multipart/form-data) | Upload tệp đính kèm |
| `GET` | `/attachments/download/{id}` | Tải file đính kèm |
| `GET` | `/activity-logs?entityType=TASK&entityId={id}` | Lịch sử thay đổi task |

---

### 12. Hồ Sơ Nhân Sự Chi Tiết (Employee Profiles)
Hỗ trợ quản lý hồ sơ nhân sự mở rộng (JSONB arrays & object) liên kết 1–1 với tài khoản người dùng (`users`).

| Method | Endpoint | Mô tả | Phân quyền |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/employee-profiles/me` | Lấy hồ sơ của user hiện tại | ADMIN, MANAGER, EMPLOYEE |
| `PUT` | `/api/employee-profiles/me` | Cập nhật hồ sơ của user hiện tại (upsert) | ADMIN, MANAGER, EMPLOYEE |
| `GET` | `/api/employee-profiles/{userId}` | Xem hồ sơ của người khác theo ID | Chỉ ADMIN (hoặc chính user đó) |
| `PUT` | `/api/employee-profiles/{userId}` | Cập nhật hồ sơ người khác theo ID | Chỉ ADMIN (hoặc chính user đó) |

**Cấu trúc Request Body mẫu (`PUT /api/employee-profiles/me`):**
```json
{
  "avatarUrl": "https://example.com/avatar.jpg",
  "phone": "0987654321",
  "dateOfBirth": "1995-08-15",
  "gender": "MALE",
  "address": "Hà Nội, Việt Nam",
  "skills": ["Java", "Spring Boot", "PostgreSQL", "React"],
  "educations": [
    {
      "school": "Đại học Bách Khoa",
      "degree": "Kỹ sư Công nghệ thông tin",
      "startYear": 2013,
      "endYear": 2018
    }
  ],
  "certifications": [
    {
      "name": "AWS Certified Solutions Architect",
      "year": 2023,
      "issuer": "Amazon Web Services"
    }
  ],
  "languages": [
    { "language": "Tiếng Việt", "level": "Bản ngữ" },
    { "language": "Tiếng Anh", "level": "TOEIC 850" }
  ],
  "notes": {
    "biography": "Senior Software Engineer với 6 năm kinh nghiệm phát triển hệ thống doanh nghiệp.",
    "emergencyContact": {
      "name": "Nguyễn Văn B",
      "relationship": "Anh trai",
      "phone": "0912345678"
    }
  }
}
```

# CV digitization with Dekt API

HR/Admin CV digitization reads PDF, DOCX, TXT, PNG, JPG/JPEG, WEBP, or BMP text locally in the browser (including OCR for image/scanned pages), then sends only the extracted text to the backend. The backend calls the OpenAI-compatible Dekt API. To configure it, paste the Dekt API key into the ignored `application-local.yml` file at the backend root (never in the frontend or tracked `application.yml`):

```yaml
dekthe:
  api-key: "YOUR_DEKTHE_API_KEY"
  base-url: https://api.dekthe.dev/v1
  chat-model: claude-haiku-5-5
  daily-limit: 20
  max-input-characters: 18000
  max-output-tokens: 1800
```

Restart the backend after changing the file. `application-local.yml` is ignored by Git. The CV scan uses one `claude-haiku-5-5` chat request per attempt, with temperature 0, JSON-only output, a 1,800-token output cap, and an 18,000-character input cap. Only the five latest work and project entries are returned, with short descriptions. The app caps requests at 20 per Vietnam calendar day in PostgreSQL and does not automatically retry provider errors. `bge-m3` is not used for CV extraction; it is intended for a future semantic employee search feature. The uploaded file is not sent to Dekt or stored by this feature; browser-extracted text is sent to the backend. HR/Admin reviews the extracted draft and saves it through the employee profile API. Without a Dekt key, the real endpoint returns a configuration error; it does not return sample data.

### Gợi ý giao task bằng vector và Claude

PostgreSQL có thể lưu embedding bằng mảng `real[]` và tính cosine trực tiếp.
Nếu muốn dùng pgvector, cài extension tương ứng với phiên bản PostgreSQL và
chạy lệnh dưới đây trước lần đầu bật tính năng:

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

Backend chọn kiểu lưu trữ khi tạo bảng `employee_profile_vectors` và giữ kiểu
đã dùng nếu bảng tồn tại. Với bảng cũ dùng `real[]`, sau khi cài pgvector
có thể dừng backend và chuyển kiểu, rồi khởi động lại:

```sql
ALTER TABLE employee_profile_vectors
    ALTER COLUMN embedding TYPE vector USING embedding::vector;
```

Chạy model embedding đa ngôn ngữ, ví dụ `ollama pull bge-m3` khi Ollama đang chạy.
Cấu hình backend rồi khởi động lại:

```powershell
$env:EMBEDDING_ENABLED='true'
$env:EMBEDDING_BASE_URL='http://localhost:11434/v1'
$env:EMBEDDING_MODEL='bge-m3'
$env:EMBEDDING_INCLUDE_DEMO='true'
```

`EMBEDDING_INCLUDE_DEMO=true` dành cho DB đồ án. Môi trường dùng hồ sơ thật
giữ mặc định `false`. Có thể đổi sang dịch vụ tương thích `POST /embeddings`
và cấu hình `EMBEDDING_API_KEY` nếu cần. Cấu hình Claude hiện có qua
`DEKTHE_API_KEY`, `DEKTHE_BASE_URL` và `DEKTHE_CHAT_MODEL`.
Claude mặc định phân tích nội dung task. Khi đã có quyền gửi bằng chứng
chuyên môn tới dịch vụ Claude, bật `EMBEDDING_CLAUDE_EXPLANATIONS=true`.
Backend gửi số thứ tự ứng viên và các trường chuyên môn đã chọn. Phản hồi
API có `reasonSource: CLAUDE` khi lý do do Claude viết và `PROFILE` khi
backend tạo lý do cục bộ.

Nếu máy đã tải llama.cpp và Qwen vào `.tools/local-embedding`, có thể khởi
động lại model local bằng `.\scripts\start-local-embedding.ps1` trong PowerShell.
Cấu hình backend tương ứng là `http://127.0.0.1:11435/v1` và model
`qwen3-embedding-0.6b`.

Backend tự tạo bảng vector và lập chỉ mục cho hồ sơ đã lưu. Sau mỗi vòng, nó
chờ 15 giây trước khi kiểm tra tiếp. Chỉ nội dung chuyên môn đã commit có thay
đổi mới cần tạo lại vector. Vector có nội dung cũ được bỏ qua khi gợi ý.
Nếu giai đoạn tạo vector chưa có kết quả, API trả trạng thái chưa sẵn sàng
để quản lý thử lại. Khi embedding tắt, API dùng luồng gợi ý trước đây.
