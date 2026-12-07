\set ON_ERROR_STOP on
BEGIN;
LOCK TABLE employee_profiles IN SHARE ROW EXCLUSIVE MODE;
CREATE TEMP TABLE profile_catalog AS SELECT * FROM jsonb_to_recordset(
'[{"user_id":2,"department":"Phòng Kinh doanh","focus":"Quản lý kinh doanh","skills":[{"name":"Lập kế hoạch doanh số","source":"department_mapping"},{"name":"Phân bổ chỉ tiêu theo kênh bán","source":"department_mapping"},{"name":"Dự báo doanh thu","source":"department_mapping"},{"name":"Đàm phán hợp đồng phân phối","source":"department_mapping"},{"name":"Theo dõi biên lợi nhuận","source":"department_mapping"},{"name":"Đào tạo đội bán hàng","source":"department_mapping"}]},
{"user_id":4,"department":"Phòng Kinh doanh","focus":"Tư vấn sản phẩm và xử lý đơn bán","skills":[{"name":"Tư vấn sản phẩm theo nhu cầu","source":"department_mapping"},{"name":"Tra cứu giá và tồn hàng","source":"department_mapping"},{"name":"Lập báo giá bán lẻ","source":"department_mapping"},{"name":"Xác nhận đơn bán","source":"department_mapping"},{"name":"Theo dõi bàn giao đơn cho kho","source":"department_mapping"}]},
{"user_id":5,"department":"Phòng Kinh doanh","focus":"Bán hàng doanh nghiệp","skills":[{"name":"Khai thác nhu cầu khách hàng doanh nghiệp","source":"department_mapping"},{"name":"Lập báo giá theo số lượng","source":"department_mapping"},{"name":"Đàm phán điều khoản bán hàng","source":"department_mapping"},{"name":"Theo dõi hợp đồng bán","source":"department_mapping"},{"name":"Quản lý cơ hội bán hàng trong CRM","source":"department_mapping"}]},
{"user_id":6,"department":"Phòng Kinh doanh","focus":"Phát triển và chăm sóc đại lý","skills":[{"name":"Tìm và đánh giá đại lý tiềm năng","source":"department_mapping"},{"name":"Triển khai chính sách chiết khấu","source":"department_mapping"},{"name":"Theo dõi đơn nhập lại của đại lý","source":"department_mapping"},{"name":"Xử lý xung đột kênh bán","source":"department_mapping"},{"name":"Duy trì quan hệ đại lý","source":"department_mapping"}]},
{"user_id":7,"department":"Phòng Kinh doanh","focus":"Phân tích doanh số và vận hành bán hàng","skills":[{"name":"Tổng hợp doanh số bằng Excel","source":"department_mapping"},{"name":"Đối chiếu đơn bán và doanh thu","source":"department_mapping"},{"name":"Phân tích tỷ lệ chuyển đổi báo giá","source":"department_mapping"},{"name":"Theo dõi mục tiêu theo nhóm hàng","source":"department_mapping"},{"name":"Lập báo cáo bán hàng định kỳ","source":"department_mapping"}]},
{"user_id":8,"department":"Phòng Marketing","focus":"Quản lý chiến dịch marketing","skills":[{"name":"Lập kế hoạch chiến dịch theo mùa bán","source":"department_mapping"},{"name":"Phân bổ ngân sách theo kênh","source":"department_mapping"},{"name":"Đo lường hiệu quả khuyến mại","source":"department_mapping"},{"name":"Phối hợp kinh doanh và kho về chương trình bán","source":"department_mapping"},{"name":"Rà soát thông điệp sản phẩm","source":"department_mapping"}]},
{"user_id":9,"department":"Phòng Marketing","focus":"Vận hành kênh bán trực tuyến","skills":[{"name":"Quản lý trang đích sản phẩm","source":"department_mapping"},{"name":"Gắn tham số theo dõi chiến dịch","source":"department_mapping"},{"name":"Đo lường lượt xem và chuyển đổi","source":"department_mapping"},{"name":"Kiểm tra trải nghiệm xem danh mục","source":"department_mapping"},{"name":"Tối ưu tìm kiếm sản phẩm","source":"department_mapping"}]},
{"user_id":10,"department":"Phòng Marketing","focus":"Khuyến mại và đối tác tiếp thị","skills":[{"name":"Lập chương trình khuyến mại","source":"department_mapping"},{"name":"Đàm phán hợp tác truyền thông","source":"department_mapping"},{"name":"Phối hợp chốt điều kiện áp dụng ưu đãi","source":"department_mapping"},{"name":"Viết thông điệp bán hàng","source":"department_mapping"},{"name":"Theo dõi phản hồi chương trình","source":"department_mapping"}]},
{"user_id":11,"department":"Phòng Marketing","focus":"Quảng cáo số và đo lường chiến dịch","skills":[{"name":"Thiết lập chiến dịch quảng cáo số","source":"department_mapping"},{"name":"Phân nhóm đối tượng mục tiêu","source":"department_mapping"},{"name":"Theo dõi chi phí theo chuyển đổi","source":"department_mapping"},{"name":"Thử nghiệm nội dung quảng cáo","source":"department_mapping"},{"name":"Báo cáo hiệu quả từng kênh","source":"department_mapping"}]},
{"user_id":12,"department":"Phòng Marketing","focus":"Nghiên cứu thị trường và nội dung danh mục","skills":[{"name":"Khảo sát nhu cầu khách hàng","source":"department_mapping"},{"name":"So sánh giá và danh mục đối thủ","source":"department_mapping"},{"name":"Viết mô tả và lợi ích sản phẩm","source":"department_mapping"},{"name":"Phân loại sản phẩm theo nhóm khách","source":"department_mapping"},{"name":"Tổng hợp xu hướng thị trường","source":"department_mapping"}]},
{"user_id":13,"department":"Phòng Mua hàng","focus":"Quản lý nguồn cung và kế hoạch mua","skills":[{"name":"Lập kế hoạch mua theo dự báo bán","source":"department_mapping"},{"name":"Phân bổ nhu cầu theo nhà cung cấp","source":"department_mapping"},{"name":"Đánh giá rủi ro thiếu hàng","source":"department_mapping"},{"name":"Rà soát chi phí và điều khoản mua","source":"department_mapping"},{"name":"Theo dõi chỉ số giao hàng đúng hạn","source":"department_mapping"}]},
{"user_id":14,"department":"Phòng Mua hàng","focus":"Tìm nguồn và đánh giá nhà cung cấp","skills":[{"name":"Tìm kiếm nhà cung cấp hàng hóa","source":"department_mapping"},{"name":"Thu thập báo giá nhà cung cấp","source":"department_mapping"},{"name":"Đánh giá mẫu và chất lượng hàng","source":"department_mapping"},{"name":"Xác minh khả năng cung ứng","source":"department_mapping"},{"name":"Lập bảng xếp hạng nhà cung cấp","source":"department_mapping"}]},
{"user_id":15,"department":"Phòng Mua hàng","focus":"Phân tích giá mua và đàm phán","skills":[{"name":"So sánh báo giá và chi phí vận chuyển","source":"department_mapping"},{"name":"Tính tổng chi phí mua hàng","source":"department_mapping"},{"name":"Đàm phán giá theo sản lượng","source":"department_mapping"},{"name":"Thương lượng điều kiện thanh toán","source":"department_mapping"},{"name":"Đề xuất phương án mua tối ưu","source":"department_mapping"}]},
{"user_id":16,"department":"Phòng Mua hàng","focus":"Theo dõi đơn mua và tiến độ giao","skills":[{"name":"Lập đơn đặt hàng (PO)","source":"department_mapping"},{"name":"Xác nhận lịch giao với nhà cung cấp","source":"department_mapping"},{"name":"Theo dõi đơn mua chậm hoặc thiếu","source":"department_mapping"},{"name":"Đối chiếu đơn mua với phiếu nhập","source":"department_mapping"},{"name":"Phối hợp kho kiểm nhận sai lệch","source":"department_mapping"}]},
{"user_id":17,"department":"Phòng Mua hàng","focus":"Chất lượng nguồn cung và bổ sung hàng","skills":[{"name":"Theo dõi tỷ lệ lỗi của nhà cung cấp","source":"department_mapping"},{"name":"Phối hợp trả hàng cho nhà cung cấp","source":"department_mapping"},{"name":"Tính nhu cầu mua theo mức tồn","source":"department_mapping"},{"name":"Đánh giá thời gian đáp ứng đơn mua","source":"department_mapping"},{"name":"Theo dõi phương án thay thế nguồn cung","source":"department_mapping"}]},
{"user_id":18,"department":"Phòng Chăm sóc khách hàng","focus":"Điều phối chăm sóc khách hàng","skills":[{"name":"Phân tuyến yêu cầu chăm sóc khách hàng","source":"department_mapping"},{"name":"Kiểm soát chất lượng phản hồi","source":"department_mapping"},{"name":"Xử lý khiếu nại chuyển cấp","source":"department_mapping"},{"name":"Theo dõi thời gian phản hồi","source":"department_mapping"},{"name":"Huấn luyện kịch bản chăm sóc sau bán","source":"department_mapping"}]},
{"user_id":19,"department":"Phòng Chăm sóc khách hàng","focus":"Hỗ trợ đơn hàng và giao nhận","skills":[{"name":"Tra cứu trạng thái đơn bán","source":"department_mapping"},{"name":"Đối chiếu vận đơn với đơn hàng","source":"department_mapping"},{"name":"Cập nhật tình trạng giao hàng","source":"department_mapping"},{"name":"Phối hợp kho xử lý giao thiếu","source":"department_mapping"},{"name":"Ghi nhận yêu cầu hỗ trợ trong CRM","source":"department_mapping"}]},
{"user_id":20,"department":"Phòng Chăm sóc khách hàng","focus":"Tiếp nhận và xử lý khiếu nại","skills":[{"name":"Xác minh nội dung khiếu nại","source":"department_mapping"},{"name":"Xử lý tình huống khách hàng không hài lòng","source":"department_mapping"},{"name":"Phân loại nguyên nhân phản ánh","source":"department_mapping"},{"name":"Theo dõi cam kết xử lý sự cố","source":"department_mapping"},{"name":"Tổng hợp phản ánh theo nhóm hàng","source":"department_mapping"}]},
{"user_id":21,"department":"Phòng Chăm sóc khách hàng","focus":"Đổi trả và chăm sóc sau bán","skills":[{"name":"Kiểm tra điều kiện đổi trả","source":"department_mapping"},{"name":"Tiếp nhận và theo dõi yêu cầu bảo hành","source":"department_mapping"},{"name":"Đối chiếu hàng trả với đơn gốc","source":"department_mapping"},{"name":"Phối hợp xác nhận hoàn tiền","source":"department_mapping"},{"name":"Khảo sát hài lòng sau xử lý","source":"department_mapping"}]},
{"user_id":22,"department":"Phòng Chăm sóc khách hàng","focus":"Hướng dẫn sử dụng và nội dung hỗ trợ","skills":[{"name":"Giải đáp câu hỏi sản phẩm","source":"department_mapping"},{"name":"Viết hướng dẫn sử dụng hàng hóa","source":"department_mapping"},{"name":"Xây dựng FAQ chăm sóc khách hàng","source":"department_mapping"},{"name":"Biên tập ảnh và video hướng dẫn","source":"department_mapping"},{"name":"Cập nhật nội dung hỗ trợ sau bán","source":"department_mapping"}]},
{"user_id":23,"department":"Phòng Kho vận","focus":"Điều phối hoạt động kho","skills":[{"name":"Lập kế hoạch ca nhập xuất kho","source":"department_mapping"},{"name":"Điều phối soạn đơn theo hạn giao","source":"department_mapping"},{"name":"Theo dõi độ chính xác tồn kho","source":"department_mapping"},{"name":"Quản lý luồng hàng đổi trả","source":"department_mapping"},{"name":"Rà soát an toàn và bố trí kho","source":"department_mapping"}]},
{"user_id":24,"department":"Phòng Kho vận","focus":"Kiểm nhận và lưu kho hàng nhập","skills":[{"name":"Kiểm đếm hàng nhập","source":"department_mapping"},{"name":"Đối chiếu hàng nhận với phiếu nhập","source":"department_mapping"},{"name":"Kiểm tra quy cách và tình trạng hàng","source":"department_mapping"},{"name":"Dán mã và định vị hàng trong kho","source":"department_mapping"},{"name":"Ghi nhận chênh lệch hàng nhập","source":"department_mapping"}]},
{"user_id":25,"department":"Phòng Kho vận","focus":"Kiểm kê và đối soát tồn kho","skills":[{"name":"Kiểm kê định kỳ theo mã SKU","source":"department_mapping"},{"name":"Đối soát tồn kho thực tế với hệ thống","source":"department_mapping"},{"name":"Phân tích nguyên nhân lệch tồn","source":"department_mapping"},{"name":"Lập báo cáo chênh lệch bằng Excel","source":"department_mapping"},{"name":"Theo dõi mã hàng cần bổ sung","source":"department_mapping"}]},
{"user_id":26,"department":"Phòng Kho vận","focus":"Điều phối giao nhận hàng xuất","skills":[{"name":"Đối soát phiếu xuất với đơn bán","source":"department_mapping"},{"name":"Lập danh sách bàn giao cho đơn vị giao nhận","source":"department_mapping"},{"name":"Theo dõi vận đơn và giao không thành công","source":"department_mapping"},{"name":"Điều phối lượt lấy hàng","source":"department_mapping"},{"name":"Xử lý chứng từ giao hàng","source":"department_mapping"}]},
{"user_id":27,"department":"Phòng Kho vận","focus":"Soạn và đóng gói đơn hàng","skills":[{"name":"Soạn hàng theo phiếu và mã SKU","source":"department_mapping"},{"name":"Kiểm tra độ chính xác đơn xuất","source":"department_mapping"},{"name":"Đóng gói theo quy cách hàng hóa","source":"department_mapping"},{"name":"In và đối chiếu nhãn giao hàng","source":"department_mapping"},{"name":"Phân loại hàng hư hỏng và hàng trả","source":"department_mapping"}]},
{"user_id":28,"department":"Phòng Nhân sự","focus":"Tuyển dụng và đào tạo vận hành thương mại","skills":[{"name":"Lập nhu cầu tuyển dụng bán hàng và kho vận","source":"department_mapping"},{"name":"Sàng lọc hồ sơ và điều phối phỏng vấn","source":"department_mapping"},{"name":"Đào tạo hội nhập và nghiệp vụ sản phẩm","source":"department_mapping"},{"name":"Quản lý hồ sơ nhân sự","source":"department_mapping"},{"name":"Theo dõi chấm công và hỗ trợ đánh giá","source":"department_mapping"}]}]'::jsonb
) AS p(user_id bigint, department text, focus text, skills jsonb);
DO $guard$
BEGIN
    IF (SELECT count(*) FROM profile_catalog c
        JOIN users u ON u.id=c.user_id
        JOIN departments d ON d.id=u.department_id AND d.name=c.department
        JOIN employee_profiles p ON p.user_id=u.id) <> 26 THEN
        RAISE EXCEPTION 'Danh sách hồ sơ hoặc phòng ban đã khác danh mục.';
    END IF;
END
$guard$;

CREATE TABLE IF NOT EXISTS profile_backup_before_department_mapping_20261205 AS
SELECT p.* FROM employee_profiles p JOIN profile_catalog c USING (user_id);

WITH cleaned AS (
    SELECT p.user_id, c.focus, c.skills AS assigned_skills,
        COALESCE((SELECT jsonb_agg(item ORDER BY ord)
            FROM jsonb_array_elements(p.skills) WITH ORDINALITY s(item, ord)
            WHERE NOT (item @> '{"isDemo":true}' OR COALESCE(item->>'source','') IN
                ('commerce_demo_v3','department_inferred','department_inferred_commerce_v2','department_mapping'))),
            '[]'::jsonb) AS retained_skills,
        COALESCE((SELECT jsonb_agg(item ORDER BY ord) FROM jsonb_array_elements(p.educations) WITH ORDINALITY s(item,ord)
            WHERE NOT (item @> '{"isDemo":true}' OR COALESCE(item->>'source','')='commerce_demo_v3')), '[]'::jsonb) AS educations,
        COALESCE((SELECT jsonb_agg(item ORDER BY ord) FROM jsonb_array_elements(p.certifications) WITH ORDINALITY s(item,ord)
            WHERE NOT (item @> '{"isDemo":true}' OR COALESCE(item->>'source','')='commerce_demo_v3')), '[]'::jsonb) AS certifications,
        COALESCE((SELECT jsonb_agg(item ORDER BY ord) FROM jsonb_array_elements(p.languages) WITH ORDINALITY s(item,ord)
            WHERE NOT (item @> '{"isDemo":true}' OR COALESCE(item->>'source','')='commerce_demo_v3')), '[]'::jsonb) AS languages,
        CASE WHEN p.notes->'demoProfile'->>'source'='commerce_demo_v3'
             AND NOT COALESCE(original.notes, '{}'::jsonb) ? 'experienceYears'
             AND p.notes->'experienceYears' = p.notes->'demoProfile'->'experienceYears'
             THEN p.notes - 'experienceYears' ELSE COALESCE(p.notes,'{}'::jsonb) END AS original_notes,
        CASE WHEN jsonb_typeof(p.notes->'workExperience')='array' THEN
            (SELECT jsonb_agg(item ORDER BY ord) FROM jsonb_array_elements(p.notes->'workExperience') WITH ORDINALITY s(item,ord)
             WHERE NOT (item @> '{"isDemo":true}' OR COALESCE(item->>'source','')='commerce_demo_v3'))
        ELSE p.notes->'workExperience' END AS retained_experience
    FROM employee_profiles p JOIN profile_catalog c USING (user_id)
    LEFT JOIN profile_backup_commerce_demo_20261204 original USING (user_id)
), merged AS (
    SELECT cleaned.*, retained_skills || COALESCE((
        SELECT jsonb_agg(item ORDER BY ord)
        FROM jsonb_array_elements(assigned_skills) WITH ORDINALITY s(item,ord)
        WHERE NOT EXISTS (
            SELECT 1 FROM jsonb_array_elements(retained_skills) k
            WHERE lower(COALESCE(k->>'name', k->>'skill', k#>>'{}')) = lower(item->>'name')
        )
    ),'[]'::jsonb) AS skills
    FROM cleaned
)
UPDATE employee_profiles p SET
    skills=m.skills,
    educations=m.educations,
    certifications=m.certifications,
    languages=m.languages,
    department_business=m.focus,
    notes=(CASE WHEN original_notes->>'professionalSummary' LIKE '[DEMO]%'
                THEN original_notes - 'professionalSummary' ELSE original_notes END)
        - 'demoProfile' - 'workExperience'
        || CASE WHEN retained_experience IS NULL THEN '{}'::jsonb
                ELSE jsonb_build_object('workExperience', retained_experience) END,
    updated_at=CURRENT_TIMESTAMP
FROM merged m
WHERE p.user_id=m.user_id;

SELECT count(*) AS updated_profiles, count(DISTINCT p.department_business) AS specialties,
    sum((SELECT count(*) FROM jsonb_array_elements(p.skills) s WHERE s->>'source'='department_mapping')) AS mapped_skills
FROM employee_profiles p JOIN profile_catalog c USING (user_id);
COMMIT;
