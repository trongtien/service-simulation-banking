-- 500 khách hàng phụ (id 11 -> 510), mỗi người 1 tài khoản có id trùng id khách hàng, chưa có đăng nhập.
-- Mỗi tỉnh/thành có 10 khách hàng, cộng thêm 160 ở 6 thành phố lớn. Ngày mở rải đều trong 365 ngày qua.
SELECT SETSEED(0.5);

WITH province_slots AS (
    SELECT p.code, p.name, n
    FROM provinces p
    LEFT JOIN (VALUES ('79', 55), ('01', 45), ('48', 20), ('31', 15), ('92', 15), ('75', 10)) AS big (code, extra)
           ON big.code = p.code
    CROSS JOIN LATERAL GENERATE_SERIES(1, 10 + COALESCE(big.extra, 0)) AS n
),
numbered AS (
    -- Xáo trộn tỉnh/thành, thứ tự giống nhau ở mọi lần chạy
    SELECT 10 + ROW_NUMBER() OVER (ORDER BY MD5(code || '-' || n) COLLATE "C") AS id, code, name
    FROM province_slots
),
randomized AS (
    SELECT id, code, name,
           RANDOM() < 0.5                    AS is_female,
           1 + FLOOR(RANDOM() * 14)::int     AS last_name,
           1 + FLOOR(RANDOM() * 8)::int      AS middle_name,
           1 + FLOOR(RANDOM() * 16)::int     AS first_name,
           1 + FLOOR(RANDOM() * 12)::int     AS street,
           1 + FLOOR(RANDOM() * 300)::int    AS house_number,
           1965 + FLOOR(RANDOM() * 43)::int  AS birth_year,
           (id - 11) * 365 / 500.0           AS opened_day
    FROM numbered
    ORDER BY id
)
INSERT INTO customers (id, cus_no, cccd, full_name, phone, email, address, province_code, created_at, updated_at)
SELECT r.id,
       -- Nhân với số lẻ không chia hết cho 5 rồi lấy phần dư: trông ngẫu nhiên mà không trùng
       r.code || LPAD((r.id * 4821390757 % 10000000000)::text, 10, '0'),
       -- CCCD: mã tỉnh 3 số, giới tính và thế kỷ sinh, 2 số cuối năm sinh, 6 số thứ tự
       '0' || r.code
           || (CASE WHEN r.birth_year >= 2000 THEN 2 ELSE 0 END + r.is_female::int)
           || RIGHT(r.birth_year::text, 2)
           || LPAD(r.id::text, 6, '0'),
       (ARRAY['Nguyễn', 'Trần', 'Lê', 'Phạm', 'Hoàng', 'Huỳnh', 'Phan', 'Vũ', 'Võ', 'Đặng', 'Bùi', 'Đỗ', 'Hồ', 'Ngô'])[r.last_name]
           || ' ' || CASE WHEN r.is_female
               THEN (ARRAY['Thị', 'Ngọc', 'Thu', 'Thanh', 'Phương', 'Kim', 'Minh', 'Khánh'])[r.middle_name]
               ELSE (ARRAY['Văn', 'Minh', 'Quốc', 'Hoàng', 'Đức', 'Thành', 'Hữu', 'Gia'])[r.middle_name] END
           || ' ' || CASE WHEN r.is_female
               THEN (ARRAY['Anh', 'Hà', 'Hương', 'Huyền', 'Lan', 'Linh', 'Mai', 'My', 'Nga', 'Nhung', 'Quỳnh', 'Thảo', 'Trang', 'Trâm', 'Vy', 'Yến'])[r.first_name]
               ELSE (ARRAY['Anh', 'Bảo', 'Dũng', 'Hải', 'Hiếu', 'Hùng', 'Huy', 'Khoa', 'Long', 'Nam', 'Phong', 'Phúc', 'Quân', 'Sơn', 'Tuấn', 'Việt'])[r.first_name] END,
       (ARRAY['032', '035', '038', '056', '070', '077', '081', '086', '090', '093', '096', '098'])[1 + r.id % 12]
           || LPAD((r.id * 7654321 % 10000000)::text, 7, '0'),
       'khachhang' || LPAD(r.id::text, 4, '0') || '@example.com',
       r.house_number || ' '
           || (ARRAY['Lê Lợi', 'Trần Hưng Đạo', 'Nguyễn Trãi', 'Hùng Vương', 'Quang Trung', 'Lý Thường Kiệt', 'Hai Bà Trưng', 'Phan Chu Trinh', 'Nguyễn Du', 'Lê Duẩn', 'Trần Phú', 'Võ Thị Sáu'])[r.street]
           || ', ' || r.name,
       r.code,
       t.opened_at,
       t.opened_at
FROM randomized r
CROSS JOIN LATERAL (
    -- Trong giờ làm việc, id lớn hơn thì mở sau
    SELECT CURRENT_DATE - 365 + FLOOR(r.opened_day)::int + TIME '09:50'
           + (r.opened_day - FLOOR(r.opened_day)) * INTERVAL '6 hours' AS opened_at
) AS t;

-- 490 tài khoản mở, trong đó 15 LOCKED; 10 tài khoản CLOSED. Hạn mức theo quy mô: 50% nhỏ, 35% vừa, 15% lớn.
INSERT INTO accounts (id, cus_no, balance, transaction_limit, account_status, created_at)
SELECT c.id,
       c.cus_no,
       0,
       CASE WHEN c.id % 20 < 10 THEN 10000000 WHEN c.id % 20 < 17 THEN 50000000 ELSE 200000000 END,
       CASE WHEN c.id % 50 = 0 THEN 'CLOSED' WHEN c.id % 33 = 0 THEN 'LOCKED' ELSE 'ACTIVE' END,
       c.created_at + INTERVAL '5 minutes'
FROM customers c
WHERE c.id > 10
ORDER BY c.id;

-- Các id trên được ghi trực tiếp, nên đẩy sequence lên để app tạo tiếp không bị trùng
SELECT SETVAL(PG_GET_SERIAL_SEQUENCE('customers', 'id'), (SELECT MAX(id) FROM customers));
SELECT SETVAL(PG_GET_SERIAL_SEQUENCE('accounts', 'id'), (SELECT MAX(id) FROM accounts));
