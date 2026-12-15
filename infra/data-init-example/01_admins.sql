-- Admin mẫu, mật khẩu chung: Admin@12345
-- Admin trong .env do app tự tạo, không nằm ở đây.
INSERT INTO admins (username, password_hash, admin_status, created_at, updated_at)
SELECT v.username,
       '{bcrypt}$2b$10$7PyrfMgMkIF5S3RnF0c5jezstCZfGgfKnL.Q791eqcPMRYII2tI1C',
       v.admin_status,
       CURRENT_DATE - 400 + TIME '08:00',
       CURRENT_DATE - v.updated_days_ago + TIME '08:00'
FROM (VALUES
    ('admin.vanhanh',  'ACTIVE', 400),
    ('admin.kiemsoat', 'ACTIVE', 400),
    ('admin.nghiviec', 'LOCKED', 30)
) AS v (username, admin_status, updated_days_ago)
ON CONFLICT (username) DO NOTHING;

-- Các phiên đã đăng xuất (refresh_token NULL), không dùng lại để đăng nhập được
INSERT INTO admin_devices (admin_id, os_type, created_at)
SELECT a.id, v.os_type, CURRENT_DATE - v.days_ago + v.login_time
FROM (VALUES
    ('admin.nghiviec', 'WEB',     45, TIME '08:05'),
    ('admin.vanhanh',  'WEB',     12, TIME '08:02'),
    ('admin.kiemsoat', 'WEB',      9, TIME '08:15'),
    ('admin.kiemsoat', 'ANDROID',  5, TIME '20:40'),
    ('admin.vanhanh',  'WEB',      1, TIME '07:58')
) AS v (username, os_type, days_ago, login_time)
JOIN admins a ON a.username = v.username
ORDER BY v.days_ago DESC;
