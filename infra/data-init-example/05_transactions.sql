-- 10.000 giao dịch của 10 tài khoản chính trong 365 ngày, cộng các giao dịch của 500 tài khoản phụ.
-- Theo đúng quy tắc của app (AccountLedger, TransactionFreeService): phí rút 0,1%, phí chuyển 0,05%, tiền ra không
-- vượt hạn mức, số dư không âm, không có giao dịch khi tài khoản bị khóa. Số dư cuối tính từ chính các giao dịch này.
-- Chọn ngẫu nhiên theo seed cố định, nên DB nào cũng ra cùng số dư; chỉ ngày giờ thay đổi theo ngày nạp.
SELECT SETSEED(0.2026);

CREATE TEMP TABLE ledger (
    seq               BIGINT GENERATED ALWAYS AS IDENTITY,
    account_id        BIGINT,
    transaction_type  VARCHAR(20),
    amount            NUMERIC(19,2),
    fee               NUMERIC(19,2) DEFAULT 0,
    location          VARCHAR(255),
    transaction_time  TIMESTAMP(6),
    transfer_no       INT -- 2 dòng cùng transfer_no là 2 vế của một lệnh chuyển khoản
) ON COMMIT DROP;

-- 10 tài khoản chính: 10 lần nộp tiền mở tài khoản + 5.080 lần nộp/rút + 2.400 lệnh chuyển khoản (4.800 dòng)
DO $$
DECLARE
    -- Số dư được giữ quanh mức này, để các tài khoản trải đủ 3 hạng LOW, MEDIUM, HIGH
    target  CONSTANT NUMERIC[] := ARRAY[85000000, 320000000, 45000000, 6000000, 150000000,
                                        28000000, 4500000, 62000000, 500000000, 20000000];
    -- Luôn chừa lại để đủ trả phí duy trì hàng tháng (thêm ở bước sau)
    reserve CONSTANT NUMERIC := 500000;
    minimum CONSTANT NUMERIC := 50000;
    balance NUMERIC[];
    limits  NUMERIC[];
    branch  TEXT[];
    usable  INT[];
    funded  INT[];
    event   RECORD;
    at_time TIMESTAMP;
    source  INT;
    dest    INT;
    other   INT;
    is_in   BOOLEAN;
    value   NUMERIC;
    place   TEXT;
    no      INT := 0;
BEGIN
    SELECT ARRAY_AGG(a.transaction_limit ORDER BY a.id), ARRAY_AGG(p.name ORDER BY a.id)
    INTO limits, branch
    FROM accounts a
    JOIN customers c ON c.cus_no = a.cus_no
    JOIN provinces p ON p.code = c.province_code
    WHERE a.id <= 10;

    balance := target;
    INSERT INTO ledger (account_id, transaction_type, amount, location, transaction_time)
    SELECT a.id, 'DEPOSIT', target[a.id], 'Quầy giao dịch ' || branch[a.id], a.created_at + INTERVAL '5 minutes'
    FROM accounts a
    WHERE a.id <= 10
    ORDER BY a.id;

    FOR event IN
        -- Lũy thừa 0,7 làm giao dịch dày dần về gần đây
        SELECT 1 + FLOOR(365 * POWER(RANDOM(), 0.7))::int AS day_no, RANDOM() AS part, n <= 2400 AS is_transfer
        FROM GENERATE_SERIES(1, 7480) AS n
        ORDER BY day_no, part
    LOOP
        -- Ngày trước: từ 7h tới 21h. Hôm nay: từ 0h tới lúc nạp, để không có giao dịch ở tương lai
        at_time := CURRENT_DATE - 365 + event.day_no + CASE
            WHEN event.day_no < 365 THEN INTERVAL '7 hours' + event.part * INTERVAL '14 hours'
            ELSE event.part * (LOCALTIMESTAMP - CURRENT_DATE)
        END;

        SELECT ARRAY_AGG(a.id ORDER BY a.id) INTO usable
        FROM accounts a
        WHERE a.id <= 10
          AND COALESCE((SELECT h.new_status FROM account_status_history h
                        WHERE h.account_id = a.id AND h.changed_at <= at_time
                        ORDER BY h.id DESC LIMIT 1), 'ACTIVE') = 'ACTIVE';

        IF event.is_transfer THEN
            -- Lấy 2 tài khoản ngẫu nhiên, bên nào dư nhiều hơn so với target thì chuyển; chọn bên nhận thì ngược lại
            SELECT ARRAY_AGG(i ORDER BY i) INTO funded FROM UNNEST(usable) AS i WHERE balance[i] >= reserve + 2 * minimum;
            source := funded[1 + FLOOR(RANDOM() * CARDINALITY(funded))::int];
            other := funded[1 + FLOOR(RANDOM() * CARDINALITY(funded))::int];
            IF balance[other] / target[other] > balance[source] / target[source] THEN
                source := other;
            END IF;

            usable := ARRAY_REMOVE(usable, source);
            dest := usable[1 + FLOOR(RANDOM() * CARDINALITY(usable))::int];
            other := usable[1 + FLOOR(RANDOM() * CARDINALITY(usable))::int];
            IF balance[other] / target[other] < balance[dest] / target[dest] THEN
                dest := other;
            END IF;

            value := LEAST(target[source], target[dest]);
            is_in := FALSE;
            place := (ARRAY['Mobile Banking', 'Mobile Banking', 'Mobile Banking', 'Internet Banking',
                            'Quầy giao dịch ' || branch[source]])[1 + FLOOR(RANDOM() * 5)::int];
        ELSE
            source := usable[1 + FLOOR(RANDOM() * CARDINALITY(usable))::int];
            value := target[source];
            is_in := RANDOM() < CASE WHEN balance[source] < target[source] THEN 0.65 ELSE 0.35 END
                     OR balance[source] < reserve + 2 * minimum;
        END IF;

        -- Phần lớn là giao dịch nhỏ, thỉnh thoảng có giao dịch lớn; làm tròn 10.000 VND
        value := GREATEST(minimum, ROUND(value * (0.01 + 0.25 * POWER(RANDOM(), 3))::numeric, -4));
        IF NOT is_in THEN
            value := LEAST(value, limits[source], TRUNC((balance[source] - reserve) / 1.001, -4));
        END IF;

        IF NOT event.is_transfer THEN
            -- Trên 10 triệu phải ra quầy; 1/5 số lần giao dịch ở tỉnh/thành khác
            other := CASE WHEN RANDOM() < 0.2 THEN 1 + FLOOR(RANDOM() * 10)::int ELSE source END;
            place := CASE WHEN RANDOM() < 0.2 OR value > 10000000 THEN 'Quầy giao dịch '
                          WHEN is_in THEN 'Máy nộp tiền CDM '
                          ELSE 'ATM ' END || branch[other];
        END IF;

        IF event.is_transfer THEN
            no := no + 1;
            INSERT INTO ledger (account_id, transaction_type, amount, fee, location, transaction_time, transfer_no)
            VALUES (source, 'TRANSFER_OUT', value, ROUND(value * 0.0005, 2), place, at_time, no),
                   (dest, 'TRANSFER_IN', value, 0, place, at_time, no);
            balance[source] := balance[source] - value - ROUND(value * 0.0005, 2);
            balance[dest] := balance[dest] + value;
        ELSIF is_in THEN
            INSERT INTO ledger (account_id, transaction_type, amount, location, transaction_time)
            VALUES (source, 'DEPOSIT', value, place, at_time);
            balance[source] := balance[source] + value;
        ELSE
            INSERT INTO ledger (account_id, transaction_type, amount, fee, location, transaction_time)
            VALUES (source, 'WITHDRAW', value, ROUND(value * 0.001, 2), place, at_time);
            balance[source] := balance[source] - value - ROUND(value * 0.001, 2);
        END IF;
    END LOOP;
END $$;

-- 110 lần trừ phí duy trì: 11 tháng trước x 10 tài khoản, 01:00 ngày đầu tiên trong tháng mà tài khoản đã mở và không bị khóa
INSERT INTO ledger (account_id, transaction_type, amount, location, transaction_time)
SELECT a.id, 'MAINTENANCE_FEE', 10000, 'Phí duy trì tài khoản', charge.at_time
FROM accounts a
CROSS JOIN GENERATE_SERIES(1, 11) AS months_ago
CROSS JOIN LATERAL (
    SELECT d.at_time
    FROM (SELECT DATE_TRUNC('month', CURRENT_DATE)::date - MAKE_INTERVAL(months => months_ago)
                 + MAKE_INTERVAL(days => n, hours => 1, secs => a.id * 0.05) AS at_time
          FROM GENERATE_SERIES(0, 9) AS n) AS d
    WHERE d.at_time::date > a.created_at::date
      AND COALESCE((SELECT h.new_status FROM account_status_history h
                    WHERE h.account_id = a.id AND h.changed_at <= d.at_time
                    ORDER BY h.id DESC LIMIT 1), 'ACTIVE') = 'ACTIVE'
    ORDER BY d.at_time
    LIMIT 1
) AS charge
WHERE a.id <= 10;

-- Tài khoản phụ: nộp tiền khi mở (trừ tài khoản đã đóng), khoảng một nửa có thêm 1 lần rút tiền
WITH opening AS (
    SELECT a.id, a.account_status, a.transaction_limit, a.created_at, p.name AS branch, RANDOM() AS r_withdraw,
           RANDOM() AS r_time,
           ROUND((CASE a.transaction_limit
                      WHEN 10000000 THEN 1000000 + 8500000 * RANDOM()
                      WHEN 50000000 THEN 12000000 + 80000000 * RANDOM()
                      ELSE 120000000 + 1300000000 * POWER(RANDOM(), 2)
                  END)::numeric, -5) AS amount
    FROM accounts a
    JOIN customers c ON c.cus_no = a.cus_no
    JOIN provinces p ON p.code = c.province_code
    WHERE a.id > 10 AND a.account_status <> 'CLOSED'
    ORDER BY a.id
)
INSERT INTO ledger (account_id, transaction_type, amount, fee, location, transaction_time)
SELECT id, 'DEPOSIT', amount, 0, 'Quầy giao dịch ' || branch, created_at + INTERVAL '5 minutes'
FROM opening
UNION ALL
SELECT w.id, 'WITHDRAW', w.amount, ROUND(w.amount * 0.001, 2),
       CASE WHEN w.amount > 10000000 THEN 'Quầy giao dịch ' ELSE 'ATM ' END || w.branch, w.at_time
FROM (
    SELECT id, branch,
           LEAST(GREATEST(100000, ROUND((amount * (0.05 + 0.25 * r_withdraw))::numeric, -5)), transaction_limit) AS amount,
           created_at + INTERVAL '10 minutes'
               + r_time * (LOCALTIMESTAMP - created_at - INTERVAL '10 minutes') AS at_time
    FROM opening
    WHERE account_status = 'ACTIVE' AND id % 2 = 0
) AS w;

-- Ghi vào bảng thật theo thứ tự thời gian, để id tăng dần theo thời gian như khi app tự ghi
CREATE TEMP TABLE numbered_ledger ON COMMIT DROP AS
SELECT ROW_NUMBER() OVER (ORDER BY transaction_time, seq) AS id, l.*
FROM ledger l;

INSERT INTO transaction (id, account_id, amount, transaction_type, fee, location, transaction_time)
SELECT id, account_id, amount, transaction_type, fee, location, transaction_time
FROM numbered_ledger
ORDER BY id;

INSERT INTO transfers (from_account_id, to_account_id, amount, fee, location,
                       outgoing_transaction_id, incoming_transaction_id, created_at)
SELECT o.account_id, i.account_id, o.amount, o.fee, o.location, o.id, i.id, o.transaction_time
FROM numbered_ledger o
JOIN numbered_ledger i ON i.transfer_no = o.transfer_no AND i.transaction_type = 'TRANSFER_IN'
WHERE o.transaction_type = 'TRANSFER_OUT'
ORDER BY o.id;

UPDATE accounts a
SET balance = t.balance
FROM (
    SELECT account_id,
           SUM(CASE WHEN transaction_type IN ('DEPOSIT', 'TRANSFER_IN') THEN amount ELSE -amount END - fee) AS balance
    FROM transaction
    GROUP BY account_id
) AS t
WHERE t.account_id = a.id;

SELECT SETVAL(PG_GET_SERIAL_SEQUENCE('transaction', 'id'), (SELECT MAX(id) FROM transaction));

ANALYZE customers, accounts, transaction, transfers;
