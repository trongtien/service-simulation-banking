-- Thêm loại giao dịch MAINTENANCE_FEE (phí duy trì tài khoản)
ALTER TABLE transaction DROP CONSTRAINT ck_transaction_type;
ALTER TABLE transaction ADD CONSTRAINT ck_transaction_type
    CHECK (transaction_type IN ('DEPOSIT', 'WITHDRAW', 'TRANSFER_IN', 'TRANSFER_OUT', 'MAINTENANCE_FEE'));
