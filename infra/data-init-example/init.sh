#!/bin/sh
# Nạp dữ liệu mẫu vào DB còn trống, sau khi app đã chạy: docker compose run --rm data-init
# Kết nối database bằng PGHOST, PGDATABASE, PGUSER, PGPASSWORD.
set -eu
cd "$(dirname "$0")"

# Có admin trong .env nghĩa là app đã khởi động xong và Flyway đã tạo đủ bảng.
# Nạp sớm hơn thì bảng admins hết trống, app sẽ không tạo admin đó nữa.
attempts=0
until has_admin=$(psql -Atc 'SELECT EXISTS (SELECT 1 FROM admins)' 2>&1) && [ "$has_admin" = "t" ]; do
    if [ "$attempts" -eq 0 ]; then
        echo "Waiting for the app to create the tables and the first admin..."
    fi
    attempts=$((attempts + 1))
    if [ "$attempts" -ge 30 ]; then
        echo "Not ready after 1 minute, no data was loaded." >&2
        echo "Start the app first, with ADMIN_USERNAME and ADMIN_PASSWORD set in infra/.env" >&2
        [ "$has_admin" = "f" ] || echo "Last error: $has_admin" >&2
        exit 1
    fi
    sleep 2
done

# Các script ghi id cố định nên chỉ nạp vào DB chưa có khách hàng
if [ "$(psql -v ON_ERROR_STOP=1 -Atc 'SELECT EXISTS (SELECT 1 FROM customers)')" = "t" ]; then
    echo "The customers table already has data, no data was loaded" >&2
    exit 1
fi

# App ghi thời gian theo giờ Việt Nam
export PGTZ=Asia/Ho_Chi_Minh PGCLIENTENCODING=UTF8

set --
for file in [0-9]*.sql; do
    set -- "$@" -f "$file"
done

# Tất cả file chạy trong 1 transaction: lỗi ở đâu cũng không để lại dữ liệu dở dang
psql -v ON_ERROR_STOP=1 -q -o /dev/null --single-transaction "$@"

psql -c "SELECT (SELECT COUNT(*) FROM customers)   AS customers,
                (SELECT COUNT(*) FROM accounts)    AS accounts,
                (SELECT COUNT(*) FROM transaction) AS transactions,
                (SELECT COUNT(*) FROM transfers)   AS transfers"
echo "Example data loaded"
