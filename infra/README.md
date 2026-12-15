# Infra – chạy app & database bằng Docker

| Service | Image                         | Port (host)        | Ghi chú                          |
|---------|-------------------------------|--------------------|----------------------------------|
| `db`    | `postgres:18-alpine`          | `127.0.0.1:5432`   | Data lưu ở volume `db-data`      |
| `app`   | `mini-core-banking-api:local` | `8080`             | Build từ `infra/Dockerfile`      |
| `data-init` | `postgres:18-alpine`      | không có           | Nạp [dữ liệu mẫu](../README.md#dữ-liệu-mẫu), chỉ chạy khi gọi lệnh |

Cấu hình (user/password/port) mặc định là `corebanking`. Muốn đổi thì:

```bash
cp infra/.env.example infra/.env   # rồi sửa giá trị trong infra/.env
```

## Cách 1 – Docker Compose (khuyên dùng)

Chạy các lệnh trong thư mục `infra/`:

```bash
docker compose up -d --build     # build app + chạy cả db và app
docker compose run --rm data-init # nạp dữ liệu mẫu, chạy sau khi app đã lên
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


## Cách 2 – `docker run` từng container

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

Đặt các biến này trong `infra/.env`: Docker Compose và app chạy bằng mvn / IDE (từ thư mục gốc của project) đều đọc file này. Ghi giá trị không có dấu nháy.

Mọi API nghiệp vụ đều cần đăng nhập admin, nên lần chạy đầu tiên phải đặt `ADMIN_USERNAME` và `ADMIN_PASSWORD`.

Schema do Flyway tạo khi app khởi động (`src/main/resources/db/migration`), Hibernate chỉ kiểm tra entity khớp với bảng (`ddl-auto=validate`).
