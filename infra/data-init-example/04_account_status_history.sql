-- Lịch sử khóa, mở, đóng tài khoản. Cột day_no: số ngày tính từ ngày mở 10 tài khoản chính (365 ngày trước).
-- 05_transactions.sql đọc bảng này để không tạo giao dịch trong lúc tài khoản bị khóa.
INSERT INTO account_status_history (account_id, old_status, new_status, reason, admin_id, user_id, changed_at)
SELECT h.account_id, h.old_status, h.new_status, h.reason, a.id, u.id, h.changed_at
FROM (
    SELECT v.account_id, v.old_status, v.new_status, v.reason, v.admin_username, v.user_username,
           CURRENT_DATE - 365 + v.day_no + v.changed_time AS changed_at
    FROM (VALUES
        (5,  120, TIME '06:10', 'ACTIVE', 'LOCKED', 'Phát hiện giao dịch bất thường, tạm khóa để xác minh', 'admin.kiemsoat', NULL),
        (5,  122, TIME '22:05', 'LOCKED', 'ACTIVE', 'Đã xác minh giao dịch với khách hàng',                 'admin.kiemsoat', NULL),
        (3,  200, TIME '06:30', 'ACTIVE', 'LOCKED', 'Mất điện thoại',                                       NULL, 'lehoangcuong'),
        (3,  202, TIME '22:15', 'LOCKED', 'ACTIVE', 'Đã tìm lại được điện thoại',                           NULL, 'lehoangcuong'),
        (8,  290, TIME '06:45', 'ACTIVE', 'LOCKED', 'Tạm khóa khi đi du lịch nước ngoài',                   NULL, 'buithilan'),
        (8,  294, TIME '22:30', 'LOCKED', 'ACTIVE', 'Đã về nước, tiếp tục sử dụng tài khoản',               NULL, 'buithilan'),
        (10, 346, TIME '06:20', 'ACTIVE', 'LOCKED', 'Nghi ngờ gian lận, chờ kết quả điều tra',              'admin.kiemsoat', NULL)
    ) AS v (account_id, day_no, changed_time, old_status, new_status, reason, admin_username, user_username)

    UNION ALL

    -- 25 tài khoản phụ bị khóa hoặc đóng ở giữa khoảng từ lúc mở tới nay
    SELECT acc.id, 'ACTIVE', acc.account_status,
           CASE acc.account_status
               WHEN 'CLOSED' THEN 'Khách hàng yêu cầu đóng tài khoản'
               ELSE (ARRAY['Thông tin định danh hết hạn, chờ cập nhật', 'Nghi ngờ gian lận',
                           'Phong tỏa theo yêu cầu của cơ quan chức năng'])[1 + (acc.id / 33 % 3)::int]
           END,
           CASE acc.account_status WHEN 'CLOSED' THEN 'admin.vanhanh' ELSE 'admin.kiemsoat' END,
           NULL,
           acc.created_at + (LOCALTIMESTAMP - acc.created_at) / 2
    FROM accounts acc
    WHERE acc.id > 10 AND acc.account_status <> 'ACTIVE'
) AS h
LEFT JOIN admins a ON a.username = h.admin_username
LEFT JOIN users u ON u.username = h.user_username
ORDER BY h.changed_at;
