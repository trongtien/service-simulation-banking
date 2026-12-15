# Infra – chạy app & database bằng Docker

| Service | Image                         | Port (host)        | Ghi chú                          |
|---------|-------------------------------|--------------------|----------------------------------|
| `db`    | `postgres:18-alpine`          | `127.0.0.1:5432`   | Data lưu ở volume `db-data`      |
| `app`   | `mini-core-banking-api:local` | `8080`             | Build từ `infra/Dockerfile`      |
| `data-init` | `postgres:18-alpine`      | không có           | Nạp [dữ liệu mẫu](#dữ-liệu-mẫu) khi DB còn trống, xong thì dừng |

Cấu hình (user/password/port) mặc định là `corebanking`. Muốn đổi thì:

```bash
cp infra/.env.example infra/.env   # rồi sửa giá trị trong infra/.env
```

## Cách 1 – Docker Compose (khuyên dùng)

Chạy các lệnh trong thư mục `infra/`:

```bash
docker compose up -d --build     # build app + chạy tất cả, nạp dữ liệu mẫu nếu DB còn trống
docker compose up -d db          # chỉ chạy database
docker compose up -d --build app # chỉ build & chạy app (tự bật db nếu chưa chạy)

docker compose ps                # trạng thái
docker compose logs -f app       # xem log app
docker compose down              # dừng (giữ data)
docker compose down -v           # dừng và XOÁ data database
```

Sau khi chạy:

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- PostgreSQL: `localhost:5432`, db/user/password `corebanking`

## Dữ liệu mẫu

Các script trong `infra/data-init-example/` được service `data-init` nạp tự động khi chạy `docker compose up -d --build`. Service này chờ app sẵn sàng (Flyway đã tạo bảng, admin trong `.env` đã có), nạp tất cả trong 1 transaction rồi dừng.

- Chỉ nạp khi bảng `customers` còn trống, nên chạy lại `up` không bị trùng và không đụng vào dữ liệu đang có.
- Tắt: đặt `INIT_EXAMPLE_DATA=false` trong `infra/.env`. Nên tắt ở mọi môi trường ngoài máy dev, vì mật khẩu của admin mẫu được công khai ở dưới.

```bash
docker compose logs data-init                              # xem kết quả nạp
docker compose down -v && docker compose up -d --build     # XOÁ toàn bộ data rồi nạp lại từ đầu

# App chạy bằng IDE / mvnw, chỉ DB trong Docker: chạy app 1 lần để tạo bảng, rồi nạp bằng tay
docker compose run --rm --no-deps -e APP_HEALTH_URL= data-init
```

| File | Nội dung |
|---|---|
| `init.sh` | Chờ app, kiểm tra DB trống, chạy các file `.sql` theo thứ tự |
| `01_admins.sql` | 3 admin, 5 phiên đăng nhập cũ |
| `02_customers.sql` | 10 khách hàng chính: đăng nhập, 30 phiên đăng nhập cũ, 10 tài khoản |
| `03_customers_bulk.sql` | 500 khách hàng phụ ở đủ 34 tỉnh/thành, mỗi người 1 tài khoản, không có đăng nhập |
| `04_account_status_history.sql` | 32 lần khóa, mở khóa, đóng tài khoản |
| `05_transactions.sql` | 10.000 giao dịch của 10 tài khoản chính (gồm 2.400 lệnh chuyển khoản), 723 giao dịch của tài khoản phụ |

Giao dịch trải trong 365 ngày tính tới lúc nạp, nên ngay sau khi nạp, thống kê theo ngày, tuần, tháng, năm đều có số liệu. Phí, hạn mức và số dư theo đúng quy tắc của app: số dư mỗi tài khoản bằng tổng các giao dịch của nó.

### 10 khách hàng chính

Đăng nhập qua `POST /auth/login`, mật khẩu chung: `Khachhang@123`. Email là `<username>@example.com`.

| Mã tài khoản | Username | Họ tên | Mã khách hàng | CCCD | Điện thoại | Tỉnh/thành |
|---|---|---|---|---|---|---|
| 1 | `nguyenvanan` | Nguyễn Văn An | `790000000001` | `079090000001` | `0901000001` | TP. Hồ Chí Minh |
| 2 | `tranthibinh` | Trần Thị Bình | `010000000002` | `001192000002` | `0901000002` | Hà Nội |
| 3 | `lehoangcuong` | Lê Hoàng Cường | `480000000003` | `048088000003` | `0901000003` | Đà Nẵng |
| 4 | `phamthidung` | Phạm Thị Dung | `310000000004` | `031199000004` | `0901000004` | Hải Phòng |
| 5 | `hoangminhduc` | Hoàng Minh Đức | `920000000005` | `092085000005` | `0901000005` | Cần Thơ |
| 6 | `vuthihanh` | Vũ Thị Hạnh | `750000000006` | `075194000006` | `0901000006` | Đồng Nai |
| 7 | `dangquockhanh` | Đặng Quốc Khánh | `460000000007` | `046201000007` | `0901000007` | Huế |
| 8 | `buithilan` | Bùi Thị Lan | `220000000008` | `022191000008` | `0901000008` | Quảng Ninh |
| 9 | `dothanhnam` | Đỗ Thành Nam | `400000000009` | `040079000009` | `0901000009` | Nghệ An |
| 10 | `ngothioanh` | Ngô Thị Oanh | `680000000010` | `068196000010` | `0901000010` | Lâm Đồng |

Mỗi khách hàng có 1 tài khoản, mã tài khoản trùng với id khách hàng. Số dư (VND) ngay sau khi nạp giống nhau ở mọi máy:

| Mã tài khoản | Số dư | Hạng | Hạn mức mỗi giao dịch | Số giao dịch | Trạng thái |
|---|---:|---|---:|---:|---|
| 1 | 81.711.315 | MEDIUM | 50.000.000 | 987 | ACTIVE |
| 2 | 312.028.435 | HIGH | 200.000.000 | 1.010 | ACTIVE |
| 3 | 25.595.425 | MEDIUM | 30.000.000 | 1.001 | ACTIVE, từng tự khóa vì mất điện thoại |
| 4 | 5.982.915 | LOW | 10.000.000 | 1.026 | ACTIVE |
| 5 | 134.016.000 | HIGH | 100.000.000 | 988 | ACTIVE, từng bị admin khóa để xác minh |
| 6 | 21.972.100 | MEDIUM | 20.000.000 | 1.032 | ACTIVE |
| 7 | 4.388.535 | LOW | 10.000.000 | 1.049 | ACTIVE |
| 8 | 65.485.830 | MEDIUM | 50.000.000 | 1.004 | ACTIVE, từng tự khóa khi đi du lịch |
| 9 | 454.174.230 | HIGH | 500.000.000 | 988 | ACTIVE |
| 10 | 18.158.195 | MEDIUM | 20.000.000 | 915 | **LOCKED** bởi admin, dùng để thử lỗi `Account is not active` |

### Admin mẫu

Đăng nhập qua `POST /auth/admin/login`, mật khẩu chung: `Admin@12345`. Admin khai báo trong `.env` vẫn được tạo như bình thường.

| Username | Trạng thái |
|---|---|
| `admin.vanhanh` | ACTIVE |
| `admin.kiemsoat` | ACTIVE |
| `admin.nghiviec` | LOCKED, đăng nhập trả `401` |

## Cách 2 – `docker run` từng container

Cách này không tự nạp dữ liệu mẫu.

Chạy các lệnh từ thư mục gốc của project:

```bash
# Network chung để app gọi db theo tên container
docker network create corebanking-net

# Database
docker run -d --name corebanking-db --network corebanking-net \
  -e POSTGRES_DB=corebanking -e POSTGRES_USER=corebanking -e POSTGRES_PASSWORD=corebanking \
  -p 127.0.0.1:5432:5432 -v corebanking-db-data:/var/lib/postgresql \
  postgres:18-alpine

# App
docker build -f infra/Dockerfile -t mini-core-banking-api:local .
docker run -d --name corebanking-app --network corebanking-net -p 8080:8080 \
  -e DB_HOST=corebanking-db \
  mini-core-banking-api:local
```

Lưu ý: không chạy cách 2 cùng lúc với cách 1, vì trùng tên container và port.

## Chạy app trên máy (IDE / mvnw), chỉ DB trong Docker

App mặc định kết nối PostgreSQL ở `localhost:5432`, nên cần bật DB trước:

```bash
cd infra && docker compose up -d db && cd ..
./mvnw spring-boot:run          # hoặc Run trong IDE
```

Test (`./mvnw test`) vẫn chạy trên H2 in-memory, không cần PostgreSQL
(override ở `src/test/resources/config/application.properties`).

## Biến môi trường của app

| Biến          | Mặc định      |
|---------------|---------------|
| `DB_HOST`     | `localhost`   |
| `DB_PORT`     | `5432`        |
| `DB_NAME`     | `corebanking` |
| `DB_USER`     | `corebanking` |
| `DB_PASSWORD` | `corebanking` |
| `JWT_SECRET`  | trống: sinh khóa ngẫu nhiên mỗi lần chạy, access token cũ mất hiệu lực khi khởi động lại. Tối thiểu 64 byte, sinh bằng `openssl rand -base64 48` |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | trống. Admin đầu tiên, chỉ được tạo khi bảng `admins` còn trống |
| `JAVA_OPTS`   | `-XX:MaxRAMPercentage=75` |

Riêng `INIT_EXAMPLE_DATA` (mặc định `true`) là của service `data-init`, app không đọc biến này.

Đặt các biến này trong `infra/.env`: Docker Compose và app chạy bằng mvn / IDE (từ thư mục gốc của project) đều đọc file này. Ghi giá trị không có dấu nháy.

Mọi API nghiệp vụ đều cần đăng nhập admin, nên lần chạy đầu tiên phải đặt `ADMIN_USERNAME` và `ADMIN_PASSWORD`.

Schema do Flyway tạo khi app khởi động (`src/main/resources/db/migration`), Hibernate chỉ kiểm tra entity khớp với bảng (`ddl-auto=validate`).
