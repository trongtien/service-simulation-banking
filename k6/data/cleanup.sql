-- Xoá hẳn mọi khách hàng mẫu (email @k6.test) cùng tài khoản và đăng nhập của họ.
-- Có lỗi ở bất kỳ bước nào, vd tài khoản đã phát sinh giao dịch, thì không xoá gì.
\set ON_ERROR_STOP on
BEGIN;

CREATE TEMP TABLE k6_customers ON COMMIT DROP AS
SELECT cus_no FROM customers WHERE email LIKE '%@k6.test';

DELETE FROM account_status_history WHERE account_id IN
    (SELECT id FROM accounts WHERE cus_no IN (SELECT cus_no FROM k6_customers));
DELETE FROM accounts WHERE cus_no IN (SELECT cus_no FROM k6_customers);
DELETE FROM user_devices WHERE user_id IN (SELECT cus_no FROM k6_customers);
DELETE FROM users WHERE cus_no IN (SELECT cus_no FROM k6_customers);
DELETE FROM customers WHERE cus_no IN (SELECT cus_no FROM k6_customers);

COMMIT;
