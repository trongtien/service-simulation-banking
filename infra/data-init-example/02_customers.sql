-- 10 khách hàng chính (thông tin đăng nhập ở infra/README.md), mỗi người 1 tài khoản có id trùng id khách hàng.
-- Mở cách đây 365 ngày. Số dư do 05_transactions.sql tính từ các giao dịch.
INSERT INTO customers (id, cus_no, cccd, full_name, phone, email, address, province_code, created_at, updated_at)
SELECT v.id, v.cus_no, v.cccd, v.full_name, v.phone, v.email, v.address, v.province_code, t.opened_at, t.opened_at
FROM (VALUES
    (1,  '790000000001', '079090000001', 'Nguyễn Văn An',    '0901000001', 'nguyenvanan@example.com',    '12 Nguyễn Huệ, Phường Sài Gòn, TP. Hồ Chí Minh', '79'),
    (2,  '010000000002', '001192000002', 'Trần Thị Bình',    '0901000002', 'tranthibinh@example.com',    '45 Tràng Tiền, Phường Hoàn Kiếm, Hà Nội',        '01'),
    (3,  '480000000003', '048088000003', 'Lê Hoàng Cường',   '0901000003', 'lehoangcuong@example.com',   '78 Bạch Đằng, Phường Hải Châu, Đà Nẵng',         '48'),
    (4,  '310000000004', '031199000004', 'Phạm Thị Dung',    '0901000004', 'phamthidung@example.com',    '23 Điện Biên Phủ, Phường Hồng Bàng, Hải Phòng',  '31'),
    (5,  '920000000005', '092085000005', 'Hoàng Minh Đức',   '0901000005', 'hoangminhduc@example.com',   '56 Hòa Bình, Phường Ninh Kiều, Cần Thơ',         '92'),
    (6,  '750000000006', '075194000006', 'Vũ Thị Hạnh',      '0901000006', 'vuthihanh@example.com',      '101 Phạm Văn Thuận, Phường Biên Hòa, Đồng Nai',  '75'),
    (7,  '460000000007', '046201000007', 'Đặng Quốc Khánh',  '0901000007', 'dangquockhanh@example.com',  '9 Lê Lợi, Phường Thuận Hóa, Huế',                '46'),
    (8,  '220000000008', '022191000008', 'Bùi Thị Lan',      '0901000008', 'buithilan@example.com',      '34 Hạ Long, Phường Bãi Cháy, Quảng Ninh',        '22'),
    (9,  '400000000009', '040079000009', 'Đỗ Thành Nam',     '0901000009', 'dothanhnam@example.com',     '67 Quang Trung, Phường Thành Vinh, Nghệ An',     '40'),
    (10, '680000000010', '068196000010', 'Ngô Thị Oanh',     '0901000010', 'ngothioanh@example.com',     '15 Trần Phú, Phường Xuân Hương, Lâm Đồng',       '68')
) AS v (id, cus_no, cccd, full_name, phone, email, address, province_code)
CROSS JOIN LATERAL (
    SELECT CURRENT_DATE - 365 + TIME '08:00' + v.id * INTERVAL '10 minutes' AS opened_at
) AS t;

-- Đăng nhập của khách hàng, mật khẩu chung: Khachhang@123. Username là phần trước @ của email.
INSERT INTO users (cus_no, username, password_hash, created_at, updated_at)
SELECT c.cus_no,
       SPLIT_PART(c.email, '@', 1),
       '{bcrypt}$2b$10$E7ilYH9vQf8kMfQUctXPQefhzxDT06BvnUtnFPcjqtMH76c5xSNdm',
       c.created_at + INTERVAL '1 hour',
       c.created_at + INTERVAL '1 hour'
FROM customers c
ORDER BY c.id;

-- Mỗi khách hàng 3 phiên đã đăng xuất trên các thiết bị khác nhau
INSERT INTO user_devices (user_id, os_type, created_at)
SELECT c.cus_no,
       (ARRAY['ANDROID', 'IOS', 'WEB'])[1 + (c.id + n) % 3],
       CURRENT_DATE - (n * 10 + c.id)::int + TIME '08:00' + c.id * INTERVAL '47 minutes'
FROM customers c
CROSS JOIN GENERATE_SERIES(1, 3) AS n
ORDER BY 3;

INSERT INTO accounts (id, cus_no, balance, transaction_limit, account_status, created_at)
SELECT c.id, c.cus_no, 0, v.transaction_limit, v.account_status, c.created_at + INTERVAL '5 minutes'
FROM (VALUES
    (1,  50000000,  'ACTIVE'),
    (2,  200000000, 'ACTIVE'),
    (3,  30000000,  'ACTIVE'),
    (4,  10000000,  'ACTIVE'),
    (5,  100000000, 'ACTIVE'),
    (6,  20000000,  'ACTIVE'),
    (7,  10000000,  'ACTIVE'),
    (8,  50000000,  'ACTIVE'),
    (9,  500000000, 'ACTIVE'),
    (10, 20000000,  'LOCKED')
) AS v (id, transaction_limit, account_status)
JOIN customers c ON c.id = v.id;
