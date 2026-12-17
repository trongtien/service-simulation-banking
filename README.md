# Core banking api

REST API mô phỏng nghiệp vụ lõi ngân hàng: quản lý khách hàng và tài khoản, nộp/rút tiền, chuyển khoản, thống kê và báo cáo tài chính.

Tech stack: Java 21, Spring Boot 4.2, PostgreSQL 18, Flyway, Docker.

## Chạy app

Cần cài Docker (có Docker Compose v2). Cách 2 cần thêm JDK 21, không cần cài Maven.

### Bước 1: tạo file cấu hình

Chạy ở thư mục gốc của project:

```bash
cp infra/.env.example infra/.env
```

File mẫu có sẵn giá trị chạy được ngay trên máy dev. Admin đầu tiên được tạo từ `ADMIN_USERNAME`, `ADMIN_PASSWORD` trong file này, chỉ khi bảng `admins` còn trống, nên muốn đổi thì sửa trước lần chạy đầu tiên.

### Bước 2: chạy app

Chọn 1 trong 2 cách.

#### Cách 1: chạy tất cả bằng Docker

Dùng khi chỉ cần app chạy để gọi API. Docker build app rồi bật PostgreSQL, Redis, app, Prometheus và Grafana:

```bash
cd infra
docker compose up -d --build
docker compose logs -f app       # chờ tới dòng "Started MiniCoreBankingApiApplication", Ctrl+C để thoát log
```

Sửa code xong thì chạy lại `docker compose up -d --build app`.

#### Cách 2: chạy app Spring trên máy, PostgreSQL và Redis trong Docker

Dùng khi đang code hoặc debug. Chạy ở thư mục gốc của project:

```bash
docker compose -f infra/docker-compose.yml up -d db redis
./mvnw spring-boot:run           # Windows: mvnw.cmd spring-boot:run
```

Chạy bằng IDE thì bật `db` và `redis` như trên, rồi Run class `MiniCoreBankingApiApplication` với working directory là thư mục gốc của project, vì app đọc cấu hình từ `infra/.env` theo đường dẫn này.

- Đang chạy app bằng cách 1 thì dừng trước để không trùng port 8080: `docker compose -f infra/docker-compose.yml stop app`.
- `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` chỉ Docker đọc. Nếu đổi các giá trị này, thêm `DB_NAME`, `DB_USER`, `DB_PASSWORD` tương ứng vào `infra/.env` cho app Spring.

### Bước 3: kiểm tra

| Địa chỉ | Nội dung |
|---|---|
| `http://localhost:8081/actuator/health` | Trạng thái app, `UP` là chạy tốt |
| `http://localhost:8080/swagger-ui.html` | Swagger UI, gọi thử API |
| `localhost:5432` | PostgreSQL, db/user/password mặc định đều là `corebanking` |
| `http://localhost:3000/d/core-banking-admin` | Dashboard Grafana (cách 1). Đăng nhập `admin`, mật khẩu là `GRAFANA_PASSWORD` trong `infra/.env`, để trống thì là `admin` |

Đăng nhập admin qua `POST /auth/admin/login` bằng tài khoản ở bước 1. Muốn có sẵn khách hàng và giao dịch để thử thì nạp [dữ liệu mẫu](#dữ-liệu-mẫu).

### Dừng app

Chạy trong thư mục `infra/`. Với cách 2, dừng app Spring bằng Ctrl+C hoặc nút Stop của IDE trước.

```bash
docker compose down              # dừng, giữ data
docker compose down -v           # dừng và XOÁ toàn bộ data trong database
```

## Thư viện sử dụng

Ngoài Spring Boot và các thư viện database (PostgreSQL driver, H2, Flyway), project dùng thêm:

| Thư viện | Phiên bản | Dùng ở |
|---|---|---|
| Spring Security, OAuth2 Resource Server | theo Spring Boot | Xác thực bằng JWT: `core/config/SecurityConfig`, `core/config/JwtConfig`, `core/security/`, `auth/` |
| springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) | 3.3.0 | Mọi controller, `core/config/OpenApiConfig` |
| Apache POI (`poi-ooxml`) | 6.0.1 | `core/services/ExportExcelService` |
| OpenPDF (`openpdf`) | 3.0.8 | `core/services/ExportPdfService` |
| OpenPDF fonts (`openpdf-fonts-extra`) | 3.0.8 | Font nhúng vào file PDF |
| Lombok | 1.18.48 | Entity, DTO, service Giúp cho việc giảm thời gian code lặp code như các phương thức get set|

## Cấu trúc thư mục

Mã nguồn chia theo **nghiệp vụ** (package by feature): mỗi module chứa đủ controller, service, DTO của nghiệp vụ đó. `core/` share code các module cùng dùng (entity, repository, config, service, xử lý lỗi).

```text
mini-core-banking-api/
├── docs/images/                    Ảnh dùng trong README
├── infra/                          Docker: Dockerfile, docker-compose.yml, .env.example
│   ├── prometheus/, grafana/       Thu thập số liệu và dashboard giám sát
│   └── data-init-example/          Script nạp dữ liệu mẫu (xem phần Dữ liệu mẫu)
├── src/main/java/com/site/corebanking/
│   ├── MiniCoreBankingApiApplication.java
│   ├── auth/                       Đăng ký, đăng nhập, refresh token, đăng xuất
│   ├── account/                    Khách hàng, tài khoản, danh mục tỉnh/thành
│   ├── payment/                    Nộp/rút tiền, chuyển khoản, phí giao dịch
│   ├── report/                     Thống kê, báo cáo tài chính, xuất Excel/PDF
│   ├── schedule/                   Giao dịch định kỳ (cron job): trừ phí duy trì tài khoản
│   └── core/                       Phần dùng chung cho mọi module
├── src/main/resources/
│   ├── application.properties      Cấu hình app, đọc biến môi trường DB_*
│   └── db/migration/               Flyway migration
├── src/test/                       Unit test và API test, cùng cấu trúc package với main
├── k6/                             Kiểm thử API và đo hiệu năng bằng k6
├── eclipse-formatter.xml           Quy tắc format code
├── pom.xml
└── mvnw, mvnw.cmd                  Maven wrapper, không cần cài Maven
```

### Bên trong một module

Các module nghiệp vụ dùng chung một bố cục.

| Folder | Chứa gì |
|---|---|
| `controllers/` | REST controller: nhận request, validate (`@Valid`), gọi service, trả response. Không chứa logic nghiệp vụ |
| `services/` | Interface của service. `services/impl/` là phần cài đặt: logic nghiệp vụ và ranh giới transaction (`@Transactional`). API tìm kiếm ghép bộ lọc động ngay trong service bằng `core/services/SpecificationBuilder`. Thành phần chỉ dùng nội bộ module, không cần interface, đặt thẳng trong `services/`, vd `AccountLedger` của `payment` |
| `dto/requests/` | Body của request, kèm ràng buộc Bean Validation |
| `dto/responses/` | Dữ liệu trả cho client. Entity không được trả thẳng ra ngoài |
| `dto/query/` | Tham số lọc, tìm kiếm, phân trang lấy từ query string |
| `mapper/` | Chuyển entity sang DTO và ngược lại |
| `enums/` | Enum chỉ module này dùng, vd định dạng file và chu kỳ của báo cáo |
| `handlers/` | Xử lý tác vụ nền của module, vd từng loại giao dịch định kỳ |
| `constants/` | Message lỗi và hằng số của module |


### `core/`: phần dùng chung

| Folder | Chứa gì |
|---|---|
| `annotation/` | Annotation phân quyền gắn trên controller: `@PublicEndpoint`, `@PrivateEndpoint`, `@RequireRole` (xem [Cách kiểm tra quyền](#cách-kiểm-tra-quyền)) |
| `config/` | Cấu hình Spring: OpenAPI/Swagger, các filter chain bảo mật (`SecurityConfig`), khóa ký JWT (`JwtConfig`) |
| `security/` | Phát hành access token, kiểm tra phiên đăng nhập của token, chuyển lỗi 401/403 về định dạng lỗi chung |
| `entities/` | JPA entity ánh xạ các bảng `customers`, `accounts`, `transaction`, `transfers`, `provinces`, `admins`, `admin_devices`, `users`, `user_devices` |
| `enums/` | Trạng thái và phân loại dùng chung: trạng thái/hạng tài khoản, loại giao dịch, vùng miền, phép so sánh cho tìm kiếm động |
| `repositories/` | Spring Data JPA repository. `view/` là các interface nhận kết quả truy vấn tổng hợp (`GROUP BY`). Mỗi thống kê có repository riêng tên `Summary...Repository`, trả thẳng interface kết quả trong `report/dto/responses/` |
| `services/` | Service dùng chung: `CusNoGenerator` sinh mã khách hàng (`cusNo`) 12 chữ số, `SpecificationBuilder` ghép điều kiện `WHERE` động (chỉ thêm bộ lọc có giá trị) cho các API tìm kiếm nhiều bộ lọc, `SecurityEndpointAccessManagerService` đọc annotation phân quyền của API đang được gọi, `TransactionFreeService` khai báo mức phí và tính phí giao dịch |
| `utils/` | Tiện ích: phân trang theo số trang, OFFSET/LIMIT (`CommonPaginationQuery`, `PageResponse`), điều kiện lọc cho `SpecificationBuilder` (`GenericSpecification`, `SearchCriteria`), kiểm tra khoảng từ–đến (`RangeValidator`) |
| `exception/` | Exception nghiệp vụ và xử lý lỗi tập trung (xem bên dưới) |
| `constants/` | Message response dùng chung |

### `core/exception/`: xử lý lỗi tập trung

Các exception nghiệp vụ, cùng một `@RestControllerAdvice` chuyển chúng thành `ErrorResponse` có chung một định dạng.

| Exception | HTTP status |
|---|---|
| `BusinessException` | 400 |
| `UnauthorizedException` | 401 |
| `ResourceNotFoundException` | 404 |
| `UnprocessableEntityException` | 422 |


### Các module nghiệp vụ

| Module | Chức năng | Endpoint |
|---|---|---|
| `auth/` | Khách hàng tự đăng ký tài khoản đăng nhập, đăng nhập, refresh token, đăng xuất. Đăng nhập, refresh token, đăng xuất, khóa và mở khóa admin | `/auth`, `/auth/admin`, `/admins` |
| `account/` | Khách hàng: tạo mới (tự sinh mã khách hàng `cusNo`), cập nhật, xoá mềm, tìm kiếm. Tài khoản: mở, đổi hạn mức giao dịch và trạng thái (khóa/mở khóa), đóng, tìm kiếm. Danh mục 34 tỉnh/thành | `/customers`, `/accounts`, `/provinces` |
| `payment/` | Nộp tiền, rút tiền, chuyển khoản giữa 2 tài khoản, tính phí giao dịch, tra cứu lịch sử giao dịch | `/transactions` |
| `report/` | Thống kê tài khoản và giao dịch theo hạng số dư, khách hàng theo tỉnh/thành. Báo cáo tài chính theo kỳ, xuất file Excel/PDF | `/statistics`, `/reports` |
| `schedule/` | Giao dịch định kỳ: job tự động trừ phí duy trì tài khoản hàng tháng | Không có, chạy nền |

Request, response và quy tắc của từng API: xem [Tài liệu API](#tài-liệu-api).

## Tài liệu API

Khi app đang chạy, Swagger UI ở `http://localhost:8080/swagger-ui.html`, gọi thử được API ngay trên trình duyệt. Chọn nhóm API ở ô **Select a definition** góc trên bên phải:

| Nhóm | Gồm | OpenAPI JSON |
|---|---|---|
| User - Khách hàng | Đăng ký, đăng nhập, refresh, đăng xuất của khách hàng, `/auth/me`, `/provinces`, xem tài khoản và giao dịch của mình, nộp, rút, chuyển khoản trên tài khoản của mình, khóa và mở khóa tài khoản của mình | `/v3/api-docs/user` |
| Admin - Quản trị | `/auth/admin/*` và mọi API nghiệp vụ | `/v3/api-docs/admin` |

Mỗi nhóm chỉ hiện API mà role đó gọi được. Swagger đọc chung annotation phân quyền trên controller (xem [Cách kiểm tra quyền](#cách-kiểm-tra-quyền)), nên đổi quyền thì Swagger tự đổi theo.

### Quy ước chung

| Mục | Quy ước |
|---|---|
| Định dạng | JSON (UTF-8). Riêng API xuất file trả về file Excel hoặc PDF |
| Số tiền | VND, tối đa 2 chữ số thập phân, vd `116998000.00` |
| Ngày | `yyyy-MM-dd`, vd `2026-12-31` |
| Thời điểm | ISO-8601 theo giờ server, không kèm múi giờ, vd `2026-12-15T00:32:30.124611` |
| Bộ lọc | Mọi bộ lọc của API danh sách đều không bắt buộc và kết hợp với nhau bằng AND. Khoảng từ–đến tính cả 2 đầu; khoảng ngày tính trọn ngày cuối. Cận "từ" lớn hơn cận "đến" thì trả `400` |

#### Xác thực và phân quyền

Gửi access token ở header của mỗi request: `Authorization: Bearer <accessToken>`. Trên Swagger UI, bấm **Authorize** rồi dán access token.

| Ai gọi được | Endpoint |
|---|---|
| Không cần đăng nhập | `/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/admin/login`, `/auth/admin/refresh`, Swagger UI, `/actuator/health` và `/actuator/prometheus` (port 8081) |
| `USER` (khách hàng) và `ADMIN` | `GET /provinces`, `GET /accounts/{id}`, `GET /transactions`, `GET /transactions/{id}`, `POST /transactions/deposit`, `POST /transactions/withdraw`, `POST /transactions/transfer`, `GET /transactions/transfer/{id}` |
| Chỉ `USER` | `GET /auth/me`, `POST /auth/logout`, `POST /accounts/{id}/lock`, `POST /accounts/{id}/unlock` |
| Chỉ `ADMIN` | `GET /auth/admin/me`, `POST /auth/admin/logout` và mọi endpoint còn lại |

`USER` chỉ xem được tài khoản và giao dịch **của chính mình**, và chỉ nộp, rút, chuyển khoản được **trên tài khoản của mình**. `ADMIN` không bị giới hạn. Với `USER`:

- Xem theo id của người khác: trả `404` như id không tồn tại.
- `GET /transactions`: chỉ trả giao dịch của mình. Lọc theo `accountId` của người khác thì danh sách rỗng.
- Nộp, rút tiền trên tài khoản của người khác: trả `404 Account ID not found`.
- Chuyển khoản từ tài khoản của người khác: trả `404 Source account not found`.

Đề bài quy định khách hàng chỉ được xem; nộp, rút, chuyển khoản là phần mở rộng thêm để mô phỏng ATM và mobile banking. App không nối với ATM hay cổng thanh toán, nên lệnh nộp tiền của `USER` được ghi ngay mà không xác nhận tiền đã nhận. Hệ thống thật phải có bước xác nhận này. Khách hàng của người gọi được xác định ở `core/services/DataScopeService`, lấy từ access token, không lấy từ tham số của request.

#### Cách kiểm tra quyền

**Trước đây: khai báo theo URL.** Mọi quy tắc viết tay trong `SecurityConfig`, tách rời khỏi controller:

```java
private static final String[] PUBLIC_PATHS = { "/auth/register", "/auth/login", "/auth/refresh", ... };

.requestMatchers("/auth/logout").hasRole(RoleEnum.USER.name())
.requestMatchers(HttpMethod.POST, "/accounts/*/lock", "/accounts/*/unlock").hasRole(RoleEnum.USER.name())
.requestMatchers("/auth/me").authenticated()
.requestMatchers(HttpMethod.GET, "/provinces").authenticated()
.anyRequest().hasRole(RoleEnum.ADMIN.name())
```

Nhược điểm: đọc controller không biết ai được gọi; thêm API hay đổi URL phải nhớ sửa cả `SecurityConfig`.

**Hiện tại: dùng custom annotation.** Quyền khai báo ngay trên controller, `SecurityConfig` không còn liệt kê URL của từng API:

| Annotation | Cần token | Ai gọi được |
|---|---|---|
| `@PublicEndpoint` | Không | Tất cả |
| `@PrivateEndpoint` | Có | Mọi role |
| `@RequireRole(...)` | Có | Một trong các role được liệt kê |
| Không gắn | Có | Chỉ `ADMIN` |

```java
@PublicEndpoint
@PostMapping("/login")

@RequireRole(RoleEnum.USER)
@PostMapping("/logout")

@RequireRole({ RoleEnum.ADMIN, RoleEnum.USER })
@GetMapping("/{id}")
```

Với mỗi request, `SecurityEndpointAccessManagerService` tìm method của controller sẽ xử lý, rồi đọc annotation của method đó:

1. `@PublicEndpoint`: cho qua, không đọc token.
2. Các trường hợp còn lại: kiểm tra token trước (sai thì `401`), rồi tới role (không đủ quyền thì `403`). Cả hai bước chạy trước khi validate body.

Quy tắc khi gắn:

- Gắn được ở class hoặc method. Annotation trên method thay thế annotation trên class, không cộng dồn.
- Một chỗ gắn nhiều annotation thì lấy cái chặt nhất: `@RequireRole`, `@PrivateEndpoint`, rồi `@PublicEndpoint`.
- Không gắn `@PublicEndpoint` ở class, vì API thêm sau sẽ tự động thành public.
- Swagger UI, `/actuator/health` và `/actuator/prometheus` không phải controller của project nên vẫn khai báo theo URL, ở `INFRA_PATHS` trong `SecurityConfig`.

#### Phân trang

Các API danh sách (`GET /customers`, `GET /accounts`, `GET /transactions`) nhận thêm 2 tham số:

| Tham số | Mặc định | Giới hạn |
|---|---|---|
| `page` | 1 | 1–1000, trang đầu tiên là 1 |
| `size` | 20 | 1–100 |

Kết quả luôn xếp mới nhất trước (id giảm dần), nên khi lật trang không bị lặp hay sót bản ghi.

```json
{
  "items": [],
  "page": 1,
  "size": 20,
  "totalElements": 3,
  "totalPages": 1
}
```

#### Lỗi

Mọi lỗi trả về cùng một định dạng:

```json
{
  "error": "Unprocessable Content",
  "message": "Amount exceeds the account transaction limit",
  "path": "/transactions/withdraw",
  "status": 422,
  "timestamp": "2026-12-15T00:32:31.085123982"
}
```

| Status | Khi nào | Ví dụ `message` |
|---|---|---|
| 400 | Body không qua validate. Lỗi của mọi field gộp vào 1 message, ngăn cách bằng `; ` | `fullName: Full name is required; cccd: CCCD must be 12 digits` |
| 400 | Body không phải JSON hợp lệ, hoặc giá trị enum không tồn tại | `Malformed request body` |
| 400 | Tham số trên URL sai kiểu, vd id không phải số | `id: invalid value` |
| 400 | Thiếu tham số bắt buộc trên query string | `format: is required` |
| 400 | Dữ liệu vi phạm ràng buộc: trùng email/SĐT/CCCD, khoảng lọc ngược, chuyển khoản cho chính mình... | `Email already exists` |
| 401 | Thiếu access token, hoặc token sai, hết hạn, phiên đã đăng xuất | `Access token is missing, invalid or expired` |
| 403 | Đã đăng nhập nhưng không có quyền gọi API này | `You do not have permission to access this resource` |
| 404 | Không tìm thấy bản ghi, hoặc URL không tồn tại | `Customer ID not found` |
| 405 | Sai HTTP method | `Request method 'PATCH' is not supported` |
| 422 | Request hợp lệ nhưng trạng thái hiện tại không cho phép: tài khoản không `ACTIVE`, vượt hạn mức, không đủ số dư... | `Account is not active` |
| 500 | Lỗi không lường trước. Chi tiết chỉ ghi vào log server, không trả cho client | `Internal error server` |

#### Giá trị enum

| Enum | Giá trị |
|---|---|
| Loại thiết bị đăng nhập (`osType`) | `ANDROID`, `IOS`, `WEB` |
| Trạng thái tài khoản (`accountStatus`) | `ACTIVE`, `LOCKED`, `CLOSED` |
| Loại giao dịch (`transactionType`) | `DEPOSIT` (nộp tiền), `WITHDRAW` (rút tiền), `TRANSFER_OUT` (chuyển đi), `TRANSFER_IN` (nhận chuyển khoản), `MAINTENANCE_FEE` (phí duy trì tài khoản) |
| Hạng tài khoản (`tier`), theo số dư | `LOW` (dưới 10 triệu), `MEDIUM` (từ 10 triệu đến dưới 100 triệu), `HIGH` (từ 100 triệu) |
| Vùng miền (`region`) | `NORTH`, `CENTRAL`, `SOUTH` |
| Kỳ thống kê giao dịch (`type`), của năm hiện tại | `DAY`, `WEEK` (thứ Hai – Chủ nhật), `MONTH`, `QUARTER_1` đến `QUARTER_4`, `YEAR`, `LAST_3_MONTHS` (3 tháng tính đến hôm nay) |

### Danh sách endpoint

| Method | Endpoint | Chức năng | Thành công |
|---|---|---|---|
| POST | `/auth/register` | Khách hàng đăng ký tài khoản đăng nhập | 201 |
| POST | `/auth/login` | Khách hàng đăng nhập | 200 |
| POST | `/auth/refresh` | Đổi refresh token lấy cặp token mới | 200 |
| POST | `/auth/logout` | Khách hàng đăng xuất | 204 |
| POST | `/auth/admin/login` | Admin đăng nhập | 200 |
| POST | `/auth/admin/refresh` | Admin đổi refresh token lấy cặp token mới | 200 |
| POST | `/auth/admin/logout` | Admin đăng xuất | 204 |
| GET | `/auth/me` | Xem khách hàng đang đăng nhập | 200 |
| GET | `/auth/admin/me` | Xem admin đang đăng nhập | 200 |
| POST | `/admins/{username}/lock` | Khóa một admin | 204 |
| POST | `/admins/{username}/unlock` | Mở khóa một admin | 204 |
| POST | `/customers` | Tạo khách hàng | 200 |
| GET | `/customers/{id}` | Xem khách hàng | 200 |
| PUT | `/customers/{id}` | Cập nhật khách hàng | 200 |
| DELETE | `/customers/{id}` | Xoá mềm khách hàng | 204 |
| GET | `/customers` | Tìm kiếm khách hàng | 200 |
| POST | `/accounts` | Mở tài khoản | 201 |
| GET | `/accounts/{id}` | Xem tài khoản | 200 |
| PUT | `/accounts/{id}` | Đổi hạn mức và trạng thái tài khoản | 200 |
| DELETE | `/accounts/{id}` | Đóng tài khoản | 204 |
| GET | `/accounts` | Tìm kiếm tài khoản | 200 |
| GET | `/accounts/{id}/status-history` | Lịch sử trạng thái tài khoản | 200 |
| POST | `/accounts/{id}/lock` | Khách hàng tự khóa tài khoản của mình | 200 |
| POST | `/accounts/{id}/unlock` | Khách hàng tự mở khóa tài khoản của mình | 200 |
| GET | `/provinces` | Danh mục tỉnh/thành | 200 |
| POST | `/transactions/deposit` | Nộp tiền | 201 |
| POST | `/transactions/withdraw` | Rút tiền | 201 |
| POST | `/transactions/transfer` | Chuyển khoản | 201 |
| GET | `/transactions/transfer/{id}` | Xem lệnh chuyển khoản | 200 |
| GET | `/transactions/{id}` | Xem giao dịch | 200 |
| GET | `/transactions` | Lịch sử giao dịch | 200 |
| GET | `/statistics/total-account-transaction-by-tier` | Thống kê tài khoản và giao dịch theo hạng | 200 |
| GET | `/statistics/total-customer-by-province` | Thống kê khách hàng theo tỉnh/thành | 200 |
| GET | `/statistics/summary-transaction-by-annual` | Thống kê giao dịch theo tuần, quý, năm hoặc khoảng ngày | 200 |
| GET | `/reports/financial/export` | Tải báo cáo tài chính (Excel/PDF) | 200 |

### Xác thực (`/auth`)

| Token | Thời hạn | Ghi chú |
|---|---|---|
| Access token | 15 phút (`app.auth.access-token-ttl`) | JWT ký HS512 (HMAC-SHA512) bằng `JWT_SECRET`, tối thiểu 64 byte |
| Refresh token | Tính từ lúc đăng nhập, refresh không gia hạn thêm. Khách hàng: 7 ngày (`app.auth.refresh-token-ttl`). Admin: 12 giờ (`app.auth.admin-refresh-token-ttl`) | Chuỗi ngẫu nhiên, dùng được 1 lần. DB chỉ lưu SHA-256 |

- Mỗi lần đăng nhập mở một phiên riêng (1 dòng trong `user_devices` với khách hàng, `admin_devices` với admin), nên đăng nhập được trên nhiều thiết bị cùng lúc.
- Mỗi request đều kiểm tra phiên: đăng xuất, khóa admin (`admin_status = 'LOCKED'`) hay xoá khách hàng có hiệu lực ngay, không chờ access token hết hạn. Phiên đọc từ Redis trước (lưu khoảng 30 giây), không có mới hỏi DB; key bị xoá khi phiên kết thúc. Khóa admin phải gọi API `/admins/{username}/lock`; sửa thẳng trong DB thì chậm tối đa khoảng 30 giây.
- Admin đầu tiên được tạo lúc khởi động từ biến môi trường `ADMIN_USERNAME`, `ADMIN_PASSWORD`, xem `infra/README.md`.

#### `POST /auth/register`: khách hàng đăng ký

| Field | Kiểu | Bắt buộc | Ràng buộc |
|---|---|---|---|
| `cusNo`, `cccd`, `phone` | string | Có | Phải khớp với cùng một khách hàng đã có trong hệ thống |
| `username` | string | Có | 4–50 ký tự: chữ không dấu, số, `.` hoặc `_`. Không phân biệt hoa thường, lưu dạng chữ thường |
| `password` | string | Có | 8–72 ký tự không dấu, không khoảng trắng, có ít nhất 1 chữ và 1 số |

Mỗi khách hàng có tối đa 1 tài khoản đăng nhập. Chưa có bước xác minh OTP.

Response `201`:

```json
{
  "username": "nguyenvana",
  "role": "USER",
  "cusNo": "792001414458",
  "fullName": "Nguyen Van A"
}
```

| Status | `message` |
|---|---|
| 400 | Lỗi validate, `Customer information does not match`, `Customer already has a login`, `Username already exists` |

#### `POST /auth/login` và `POST /auth/admin/login`: đăng nhập

Khách hàng và admin đều gửi `username`, `password`, `osType`. Response `200`:

```json
{
  "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "refreshToken": "BhvbolwjZ1Ec4jq2E3B5KDm1rMCQyCpF-XXxdtJg1hE"
}
```

Sai username hay sai mật khẩu đều trả `401 Username or password is incorrect`.

#### `POST /auth/refresh` và `POST /auth/admin/refresh`: lấy token mới

Body: `{"refreshToken": "..."}`. Trả cặp token mới theo cùng định dạng như đăng nhập; refresh token cũ hết dùng được. Token sai, đã dùng, hết hạn hoặc phiên đã đăng xuất: `401 Refresh token is invalid or expired`. Refresh token của khách hàng không dùng được ở endpoint của admin và ngược lại.

#### `POST /auth/logout` và `POST /auth/admin/logout`: đăng xuất

Không có body. Kết thúc phiên của access token đang dùng, các thiết bị khác không bị ảnh hưởng. Trả `204`.

#### `GET /auth/me` và `GET /auth/admin/me`: người đang đăng nhập

Trả cùng định dạng như response đăng ký. Với admin chỉ có `username` và `role`.

#### `POST /admins/{username}/lock` và `POST /admins/{username}/unlock`: khóa, mở khóa admin

Chỉ admin gọi được, không có body, trả `204`. Khóa thì mọi phiên của admin đó kết thúc ngay. Cả khóa và mở khóa đều xoá profile của admin đó trong Redis. Mở khóa xong phải đăng nhập lại, phiên cũ không dùng lại được. Người khóa chỉ được ghi vào log, chưa lưu lịch sử trong DB.

| Status | `message` |
|---|---|
| 404 | `Admin not found` |
| 422 | `You cannot lock your own admin account` |

### Khách hàng (`/customers`)

#### `POST /customers`: tạo khách hàng

| Field | Kiểu | Bắt buộc | Ràng buộc |
|---|---|---|---|
| `fullName` | string | Có | Tối đa 100 ký tự |
| `cccd` | string | Có | Đúng 12 chữ số. Không sửa được sau khi tạo |
| `phone` | string | Có | Số di động Việt Nam: 10 chữ số, bắt đầu bằng 03, 05, 07, 08 hoặc 09 |
| `email` | string | Có | Email hợp lệ, tối đa 100 ký tự |
| `address` | string | Không | Tối đa 255 ký tự |
| `provinceCode` | string | Có | 2 chữ số, phải có trong `GET /provinces` |

- Email, số điện thoại và CCCD không được trùng với khách hàng khác, kể cả khách hàng đã xoá.
- Server tự sinh mã khách hàng `cusNo` 12 chữ số: 2 số đầu là mã tỉnh, 10 số sau ngẫu nhiên. `cusNo` không bao giờ đổi và dùng để mở, tìm tài khoản của khách hàng.

Request:

```json
{
  "fullName": "Nguyen Van A",
  "cccd": "079203001234",
  "phone": "0912345678",
  "email": "a@example.com",
  "address": "123 Nguyen Hue, Ben Nghe, Quan 1",
  "provinceCode": "79"
}
```

Response `200`:

```json
{
  "address": "123 Nguyen Hue, Ben Nghe, Quan 1",
  "cccd": "079203001234",
  "createdAt": "2026-12-15T00:32:29.095226",
  "cusNo": "792001414458",
  "email": "a@example.com",
  "fullName": "Nguyen Van A",
  "id": 1,
  "phone": "0912345678",
  "provinceCode": "79",
  "provinceName": "TP. Hồ Chí Minh",
  "updatedAt": "2026-12-15T00:32:29.095226"
}
```

| Status | `message` |
|---|---|
| 400 | Lỗi validate, vd `cccd: CCCD must be 12 digits` |
| 400 | `Email already exists`, `Phone already exists`, `CCCD already exists` |
| 400 | `Email, phone or CCCD already exists`: 2 request tạo trùng thông tin chạy cùng lúc |
| 400 | `Province code not found` |

#### `GET /customers/{id}`: xem khách hàng

Trả khách hàng theo cùng định dạng như trên. Khách hàng không tồn tại hoặc đã xoá: `404 Customer ID not found`.

#### `PUT /customers/{id}`: cập nhật khách hàng

Body gồm `fullName`, `phone`, `email`, `address`, `provinceCode`, cùng ràng buộc như khi tạo. CCCD và `cusNo` không đổi được. Email và số điện thoại mới không được trùng với khách hàng khác.

| Status | `message` |
|---|---|
| 400 | Lỗi validate, `Email already exists`, `Phone already exists`, `Province code not found` |
| 404 | `Customer ID not found` |

#### `DELETE /customers/{id}`: xoá khách hàng

- Xoá mềm: dữ liệu vẫn giữ trong database, nhưng khách hàng bị ẩn khỏi mọi API. Email, số điện thoại, CCCD và `cusNo` của khách hàng đó vẫn bị giữ, không dùng lại được.
- Mọi tài khoản của khách hàng phải đã đóng (`CLOSED`).
- Trả `204`, không có body.

| Status | `message` |
|---|---|
| 404 | `Customer ID not found` |
| 422 | `Customer still has accounts that are not closed` |

#### `GET /customers`: tìm kiếm khách hàng

| Tham số | Lọc theo |
|---|---|
| `keyword` | Chuỗi nằm trong họ tên, email hoặc số điện thoại, không phân biệt hoa thường |
| `cusNo` | Đúng mã khách hàng (12 chữ số) |
| `cccd` | Đúng số CCCD (12 chữ số) |
| `provinceCode` | Mã tỉnh/thành |
| `region` | Vùng miền |
| `createdFrom`, `createdTo` | Ngày tạo khách hàng |

Kèm tham số phân trang. Khách hàng đã xoá không xuất hiện trong kết quả. Ví dụ: `GET /customers?keyword=nguyen&region=SOUTH&page=1&size=20`.

### Tài khoản (`/accounts`)

#### `POST /accounts`: mở tài khoản

| Field | Kiểu | Bắt buộc | Ràng buộc |
|---|---|---|---|
| `cusNo` | string | Có | Mã khách hàng, đúng 12 chữ số. Khách hàng tồn tại và chưa bị xoá |
| `transactionLimit` | number | Có | Lớn hơn 0, tối đa 2 chữ số thập phân. Số tiền tối đa cho mỗi lần rút hoặc chuyển khoản |

Tài khoản mới ở trạng thái `ACTIVE`, số dư 0. Nạp tiền bằng `POST /transactions/deposit`.

Request:

```json
{
  "cusNo": "792001414458",
  "transactionLimit": 50000000
}
```

Response `201`:

```json
{
  "accountStatus": "ACTIVE",
  "balance": 0,
  "createdAt": "2026-12-15T00:32:30.124610788",
  "cusNo": "792001414458",
  "customerFullName": "Nguyen Van An",
  "id": 1,
  "transactionLimit": 50000000
}
```

| Status | `message` |
|---|---|
| 400 | Lỗi validate, vd `transactionLimit: Transaction limit must be greater than 0` |
| 404 | `Customer number not found` |

#### `GET /accounts/{id}`: xem tài khoản

```json
{
  "accountStatus": "ACTIVE",
  "balance": 116998000.00,
  "createdAt": "2026-12-15T00:32:30.124611",
  "cusNo": "792001414458",
  "customerFullName": "Nguyen Van An",
  "id": 1,
  "transactionLimit": 50000000.00
}
```

Không tìm thấy: `404 Account ID not found`.

#### `PUT /accounts/{id}`: đổi hạn mức và trạng thái

| Field | Kiểu | Bắt buộc | Ràng buộc |
|---|---|---|---|
| `transactionLimit` | number | Có | Như khi mở tài khoản |
| `accountStatus` | string | Có | `ACTIVE`, `LOCKED` hoặc `CLOSED` |
| `statusReason` | string | Khi trạng thái thay đổi | Lý do, tối đa 255 ký tự |

- `ACTIVE` và `LOCKED` đổi qua lại tự do. Tài khoản `LOCKED` không nộp, rút, chuyển hay nhận chuyển khoản được.
- Admin chuyển tài khoản sang `LOCKED` thì khách hàng bị đăng xuất ngay trên mọi thiết bị, kể cả khi còn tài khoản khác không bị khóa. Khách hàng vẫn đăng nhập lại để xem được. Admin khóa hay mở khóa đều xoá profile của khách hàng trong Redis.
- Chuyển sang `CLOSED` chỉ khi số dư bằng 0. `CLOSED` là trạng thái cuối: tài khoản đã đóng không sửa được nữa.
- Mỗi lần trạng thái thay đổi, hệ thống ghi 1 dòng vào lịch sử trạng thái trong cùng transaction. Chỉ đổi hạn mức thì không ghi và không cần `statusReason`.

| Status | `message` |
|---|---|
| 400 | Lỗi validate, giá trị `accountStatus` không tồn tại (`Malformed request body`) |
| 400 | `statusReason: Reason is required when the account status changes` |
| 404 | `Account ID not found` |
| 422 | `Account balance must be zero before closing`, `Account is closed and can no longer be changed` |

#### `DELETE /accounts/{id}`: đóng tài khoản

Chuyển tài khoản sang `CLOSED`; tài khoản và lịch sử giao dịch vẫn được giữ. Số dư phải bằng 0. Đóng một tài khoản đã đóng thì không làm gì và vẫn trả `204`.

Tham số `reason` trên query string là bắt buộc, tối đa 255 ký tự, và được ghi vào lịch sử trạng thái. Ví dụ: `DELETE /accounts/1?reason=Khách hàng yêu cầu đóng`.

| Status | `message` |
|---|---|
| 400 | `reason: Reason is required` |
| 404 | `Account ID not found` |
| 422 | `Account balance must be zero before closing` |

#### `GET /accounts`: tìm kiếm tài khoản

| Tham số | Lọc theo |
|---|---|
| `cusNo` | Mã khách hàng của chủ tài khoản (12 chữ số) |
| `accountStatus` | Trạng thái |
| `minBalance`, `maxBalance` | Khoảng số dư |
| `createdFrom`, `createdTo` | Ngày mở tài khoản |

Kèm tham số phân trang. Khoảng ngược trả `400 minBalance must be less than or equal to maxBalance` hoặc `400 createdFrom must be before or equal to createdTo`.

#### `GET /accounts/{id}/status-history`: lịch sử trạng thái

Mọi lần đổi trạng thái của tài khoản, mới nhất trước, kèm tham số phân trang. Chỉ admin xem được. `changedByRole` cho biết người thực hiện là `ADMIN` hay `USER` (chính khách hàng), `changedBy` là username của người đó, lấy từ access token.

```json
{
  "items": [
    {
      "accountId": 1,
      "changedAt": "2026-12-15T11:30:12.482913",
      "changedBy": "admin",
      "changedByRole": "ADMIN",
      "id": 1,
      "newStatus": "LOCKED",
      "oldStatus": "ACTIVE",
      "reason": "Nghi ngờ gian lận"
    }
  ],
  "page": 1,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Không tìm thấy tài khoản: `404 Account ID not found`.

#### `POST /accounts/{id}/lock` và `POST /accounts/{id}/unlock`: khách hàng tự khóa, mở khóa

Tính năng bổ sung ngoài đề bài, vd khách hàng mất điện thoại cần khóa tài khoản ngay.

Body: `{"reason": "Mất điện thoại"}`, bắt buộc, tối đa 255 ký tự. Trả tài khoản theo cùng định dạng như `GET /accounts/{id}`.

- Chỉ thao tác được trên tài khoản của chính mình. Tài khoản của người khác trả `404` như tài khoản không tồn tại.
- Chỉ mở khóa được khi lần khóa gần nhất do chính khách hàng thực hiện. Khóa của admin thì chỉ admin mở được.
- Khóa tài khoản đang khóa, hoặc mở tài khoản đang mở: không làm gì và không ghi lịch sử. Vì vậy, muốn chặn khách hàng tự mở một tài khoản họ đã khóa, admin phải mở khóa rồi khóa lại.

| Status | `message` |
|---|---|
| 400 | `reason: Reason is required` |
| 404 | `Account ID not found` |
| 422 | `Account was locked by the bank and can only be unlocked by the bank`, `Account is closed and can no longer be changed` |

### Tỉnh/thành (`/provinces`)

#### `GET /provinces`: danh mục tỉnh/thành

Trả đủ 34 tỉnh/thành, không phân trang. Dùng `code` làm `provinceCode` khi tạo hoặc cập nhật khách hàng.

```json
[
  { "code": "01", "name": "Hà Nội", "region": "NORTH" },
  { "code": "04", "name": "Cao Bằng", "region": "NORTH" }
]
```

### Giao dịch (`/transactions`)

Quy tắc chung của các thao tác làm thay đổi số dư:

| Quy tắc | Nộp tiền | Rút tiền | Chuyển khoản |
|---|---|---|---|
| Tài khoản phải `ACTIVE` | Có | Có | Cả tài khoản chuyển lẫn tài khoản nhận |
| `amount` không vượt hạn mức giao dịch (`transactionLimit`) | Không áp dụng | Có | Theo hạn mức của tài khoản chuyển |
| Số dư phải đủ cho `amount` + phí | Không áp dụng | Có | Trên tài khoản chuyển |
| Phí | Miễn phí | 0,1% `amount` | 0,05% `amount`, bên chuyển trả, bên nhận miễn phí |

- Phí làm tròn 2 chữ số thập phân (HALF_UP), trừ thẳng vào số dư và ghi ở field `fee` của giao dịch.
- Tỷ lệ phí khai báo cố định trong `core/services/TransactionFreeService`. Đổi phí phải sửa code và build lại.
- Mỗi thao tác khóa dòng tài khoản (`SELECT ... FOR UPDATE`) cho tới hết DB transaction, nên 2 request cùng lúc trên một tài khoản không ghi đè số dư của nhau.
- Mọi thay đổi số dư đi qua `AccountLedger.post` (module `payment`). Hàm này tự kiểm tra các quy tắc trên (`ACTIVE`, hạn mức với tiền ra, số dư sau giao dịch không âm), tính phí theo `TransactionFreeService` (module `core`) rồi ghi bút toán, nên luồng giao dịch mới không thể bỏ sót quy tắc.

#### `POST /transactions/deposit` và `POST /transactions/withdraw`: nộp tiền, rút tiền

| Field | Kiểu | Bắt buộc | Ràng buộc |
|---|---|---|---|
| `accountId` | number | Có | |
| `amount` | number | Có | Lớn hơn 0, tối đa 2 chữ số thập phân |
| `location` | string | Có | Địa điểm giao dịch, tối đa 255 ký tự |

Request rút tiền:

```json
{
  "accountId": 1,
  "amount": 1000000,
  "location": "ATM 12 Nguyen Hue, Q1, TP.HCM"
}
```

Response `201`:

```json
{
  "accountId": 1,
  "amount": 1000000,
  "fee": 1000.00,
  "id": 2,
  "location": "ATM 12 Nguyen Hue, Q1, TP.HCM",
  "transactionTime": "2026-12-15T00:32:30.988875531",
  "transactionType": "WITHDRAW"
}
```

| Status | `message` | Nộp | Rút |
|---|---|---|---|
| 400 | Lỗi validate, vd `amount: Amount must be greater than 0` | Có | Có |
| 404 | `Account ID not found` | Có | Có |
| 422 | `Account is not active` | Có | Có |
| 422 | `Amount exceeds the account transaction limit` | | Có |
| 422 | `Insufficient available balance (amount + fee)` | | Có |

#### `POST /transactions/transfer`: chuyển khoản

| Field | Kiểu | Bắt buộc | Ràng buộc |
|---|---|---|---|
| `fromAccountId` | number | Có | Tài khoản chuyển |
| `toAccountId` | number | Có | Tài khoản nhận, khác tài khoản chuyển |
| `amount` | number | Có | Lớn hơn 0, tối đa 2 chữ số thập phân |
| `location` | string | Có | Kênh hoặc địa điểm thực hiện, tối đa 255 ký tự |

- Ghi 2 giao dịch trong cùng 1 DB transaction: `TRANSFER_OUT` trên tài khoản chuyển (trừ `amount` + phí) và `TRANSFER_IN` trên tài khoản nhận (cộng `amount`). Lỗi ở bất kỳ bước nào thì không giao dịch nào được ghi.
- Hai tài khoản bị khóa theo thứ tự id tăng dần, nên 2 lệnh ngược chiều (A→B và B→A) chạy cùng lúc không bị deadlock.

Request:

```json
{
  "fromAccountId": 1,
  "toAccountId": 2,
  "amount": 2000000,
  "location": "Mobile banking"
}
```

Response `201`:

```json
{
  "id": 1,
  "fromAccountId": 1,
  "toAccountId": 2,
  "amount": 2000000,
  "fee": 1000.00,
  "location": "Mobile banking",
  "outgoingTransactionId": 3,
  "incomingTransactionId": 4,
  "createdAt": "2026-12-15T00:32:31.186954016"
}
```

`outgoingTransactionId` và `incomingTransactionId` là id của 2 giao dịch `TRANSFER_OUT` và `TRANSFER_IN`, xem được qua `GET /transactions/{id}`.

| Status | `message` |
|---|---|
| 400 | Lỗi validate, `Source and destination account must be different` |
| 404 | `Source account not found`, `Destination account not found` |
| 422 | `Source account is not active`, `Destination account is not active` |
| 422 | `Amount exceeds the account transaction limit`, `Insufficient available balance (amount + fee)` |

#### `GET /transactions/transfer/{id}`: xem lệnh chuyển khoản

Trả lệnh chuyển khoản theo cùng định dạng như response khi tạo. `USER` chỉ xem được lệnh chuyển từ tài khoản của mình; bên nhận xem tiền vào qua `GET /transactions`. Không tìm thấy: `404 Transfer ID not found`.

#### `GET /transactions/{id}`: xem giao dịch

Trả 1 giao dịch theo cùng định dạng như response nộp/rút tiền. Không tìm thấy: `404 Transaction ID not found`.

#### `GET /transactions`: lịch sử giao dịch

| Tham số | Lọc theo |
|---|---|
| `accountId` | Tài khoản |
| `transactionType` | Loại giao dịch |
| `minAmount`, `maxAmount` | Khoảng số tiền giao dịch (không tính phí) |
| `fromDate`, `toDate` | Ngày giao dịch |

Kèm tham số phân trang. Ví dụ `GET /transactions?accountId=1&page=1&size=2`:

```json
{
  "items": [
    {
      "accountId": 1,
      "amount": 2000000.00,
      "fee": 1000.00,
      "id": 3,
      "location": "Mobile banking",
      "transactionTime": "2026-12-15T00:32:31.182914",
      "transactionType": "TRANSFER_OUT"
    },
    {
      "accountId": 1,
      "amount": 1000000.00,
      "fee": 1000.00,
      "id": 2,
      "location": "ATM 12 Nguyen Hue, Q1, TP.HCM",
      "transactionTime": "2026-12-15T00:32:30.988876",
      "transactionType": "WITHDRAW"
    }
  ],
  "page": 1,
  "size": 2,
  "totalElements": 3,
  "totalPages": 2
}
```

Khoảng ngược trả `400 minAmount must be less than or equal to maxAmount` hoặc `400 fromDate must be before or equal to toDate`.

### Phí duy trì tài khoản (job hàng tháng)

`MaintenanceFeeJob` (Spring `@Scheduled`) chạy lúc 01:00 các ngày 1 đến 10 hàng tháng, trừ 10.000 VND của mọi tài khoản `ACTIVE`. Mỗi lần trừ là 1 giao dịch `MAINTENANCE_FEE`, xem qua `GET /transactions?transactionType=MAINTENANCE_FEE`.

- Mỗi tài khoản chỉ bị trừ 1 lần mỗi tháng, kể cả khi job chạy lại hoặc chạy trên nhiều instance.
- Tài khoản không đủ số dư, hoặc có hạn mức giao dịch nhỏ hơn mức phí, được bỏ qua và ghi log. Tài khoản `LOCKED`, `CLOSED` không bị trừ.
- Chạy 10 ngày liên tiếp để thu bù: tài khoản thiếu số dư, hoặc ngày app bị tắt, được thử lại ở ngày kế tiếp. Hết ngày 10 mà chưa thu được thì bỏ qua tháng đó.
- Tài khoản mở trong các ngày 1 đến 9 bị trừ phí ngay trong tháng đó.
- Mức phí khai báo cố định trong `core/services/TransactionFreeService`, đổi phí phải sửa code và build lại. Lịch chạy vẫn đổi được bằng cấu hình.

| Cấu hình | Mặc định | Ý nghĩa |
|---|---|---|
| `app.maintenance-fee.cron` | `0 0 1 1-10 * *` | Lịch chạy. Đặt `-` để tắt |

### Thống kê (`/statistics`)

#### `GET /statistics/total-account-transaction-by-tier`: tài khoản và giao dịch theo hạng

- Gom các tài khoản chưa đóng (`ACTIVE`, `LOCKED`) theo hạng của số dư hiện tại, kèm tổng số dư và tổng số giao dịch của các tài khoản trong từng hạng.
- Tài khoản `CLOSED` không được tính: số dư của chúng luôn bằng 0, nếu tính sẽ làm phình hạng `LOW`.
- Luôn trả đủ 3 hạng theo thứ tự số dư tăng dần; hạng không có tài khoản thì số lượng bằng 0.

```json
[
  { "tier": "LOW", "accountCount": 1, "totalBalance": 2150000.50, "transactionCount": 2 },
  { "tier": "MEDIUM", "accountCount": 0, "totalBalance": 0, "transactionCount": 0 },
  { "tier": "HIGH", "accountCount": 1, "totalBalance": 116998000.00, "transactionCount": 3 }
]
```

#### `GET /statistics/total-customer-by-province`: khách hàng theo tỉnh/thành

Số khách hàng (không tính khách hàng đã xoá) theo tỉnh/thành, kèm vùng miền của tỉnh. Luôn trả đủ 34 tỉnh/thành, tỉnh đông khách hàng nhất đứng trước.

Ví dụ, rút gọn còn 3 tỉnh:

```json
[
  { "region": "SOUTH", "provinceCode": "79", "provinceName": "TP. Hồ Chí Minh", "customerCount": 2 },
  { "region": "NORTH", "provinceCode": "01", "provinceName": "Hà Nội", "customerCount": 1 },
  { "region": "CENTRAL", "provinceCode": "48", "provinceName": "Đà Nẵng", "customerCount": 0 }
]
```

#### `GET /statistics/summary-transaction-by-annual`: giao dịch trong một kỳ

Chọn **một trong hai** cách: truyền `type`, hoặc truyền cả `fromDate` và `toDate`. Không truyền gì, truyền `type` cùng với cả 2 ngày, hoặc `fromDate` sau `toDate` thì lấy hôm nay.

| Tham số | Mô tả |
|---|---|
| `type` | Kỳ tính theo ngày hiện tại, vd `WEEK` là tuần này, `QUARTER_4` là quý 4 năm nay |
| `fromDate`, `toDate` | Khoảng ngày tự chọn, tính trọn ngày ở cả 2 đầu |
| `transactionTypes` | Loại giao dịch cần tính, nhiều loại cách nhau bằng dấu phẩy, vd `DEPOSIT,WITHDRAW` |

- Không truyền `transactionTypes` thì chỉ tính `DEPOSIT`, `WITHDRAW`, `TRANSFER_OUT`. Không tính `TRANSFER_IN` vì cùng một lần chuyển khoản với `TRANSFER_OUT`, và `MAINTENANCE_FEE` vì không phải giao dịch của khách hàng.
- Kỳ không có giao dịch: số lượng và tổng bằng 0, `maxAmount`, `minAmount`, `averageAmount` là `null`.

```json
{
  "transactionCount": 3,
  "totalAmount": 6000000.00,
  "maxAmount": 3000000.00,
  "minAmount": 1000000.00,
  "averageAmount": 2000000.00,
  "totalFee": 3500.00
}
```

| HTTP | Message |
|---|---|
| 400 | `fromDate and toDate must be provided together` |
| 400 | `type: invalid value`, `transactionTypes: invalid value` |

### Báo cáo tài chính (`/reports`)

#### `GET /reports/financial/export`: tải báo cáo tài chính

| Tham số | Bắt buộc | Mô tả |
|---|---|---|
| `fromDate` | Có | Ngày đầu kỳ |
| `toDate` | Có | Ngày cuối kỳ, tính trọn ngày |
| `format` | Không | `EXCEL` (mặc định) hoặc `PDF` |

Trả về file tải xuống (`Content-Disposition: attachment`), tên dạng `financial-report_2026-12-01_2026-12-31.xlsx` hoặc `.pdf`. Hai định dạng có cùng nội dung, gồm 3 bảng (mỗi bảng là 1 sheet trong Excel):

| Bảng | Nội dung |
|---|---|
| Tổng quan | Kỳ báo cáo và tổng phí giao dịch đã thu trong kỳ (không gồm phí duy trì) |
| Số dư theo hạng | Số tài khoản chưa đóng và tổng số dư **hiện tại** theo từng hạng |
| Xu hướng giao dịch | Số giao dịch và tổng tiền theo từng ngày trong kỳ, chỉ tính `DEPOSIT`, `WITHDRAW`, `TRANSFER_OUT`. Ngày không có giao dịch thì không có dòng |

Tối đa 2 lượt xuất chạy cùng lúc, lượt tiếp theo phải chờ. Đổi bằng `app.report.max-concurrent-exports` (`-1` là không giới hạn). Lý do chọn giới hạn này: [Đo hiệu năng xuất file](#đo-hiệu-năng-xuất-file).

```bash
curl -OJ -H "Authorization: Bearer $TOKEN" "http://localhost:8080/reports/financial/export?fromDate=2026-12-01&toDate=2026-12-31&format=PDF"
```

| HTTP | Message |
|---|---|
| 400 | `fromDate: is required`, `toDate: is required`, `format: invalid value` |
| 400 | `fromDate must be before or equal to toDate` |

## Đo hiệu năng xuất file

Xuất Excel/PDF là tác vụ nặng, nên project đo bằng k6 xem nhiều người cùng xuất file có làm chậm các API khác không.

**Bài test:** 8 người liên tục xuất PDF cả năm 2026, cùng lúc có 20 lượt/giây gọi `GET /customers`. App bật Virtual Threads, dữ liệu 10.723 giao dịch, chạy trên laptop 2 nhân 4 luồng. So sánh 2 cấu hình:

- **B:** không giới hạn số lượt xuất chạy cùng lúc (`app.report.max-concurrent-exports=-1`)
- **C:** tối đa 2 lượt, lượt tiếp theo phải chờ (mặc định của app)

| Kết quả | B: không giới hạn | C: giới hạn 2 |
|---|---:|---:|
| `GET /customers` trong lúc xuất file, p95 | 604,6 ms | **24,2 ms** |
| Xuất 1 file, p95 | 724,9 ms | **487,8 ms** |
| Số file mỗi giây | 19,8 | **21,9** |

Giới hạn 2 lượt giữ cho API khác không bị chậm, mà số file xuất được còn nhiều hơn, nên app dùng cấu hình C.

Chi tiết máy đo, từng lần chạy, giải thích và cách chạy lại: **[Báo cáo đo hiệu năng xuất file](k6/report/README.md)**.

## Load test API khách hàng

Đo bằng k6 và theo dõi bằng Grafana để biết app chịu được bao nhiêu tải và chỗ nào nghẽn trước.

**Kết luận: app chạy ổn tới 200 lượt/giây và quá tải ở 300 lượt/giây.** Ở mức 300, p95 tăng từ 46 ms lên 2,33 giây vì CPU máy đã hết và request phải xếp hàng chờ kết nối database. Không có request nào bị lỗi.

### Cách đo

| Thông tin | Giá trị |
|---|---|
| Script | [`k6/customer/load.js`](k6/customer/load.js) |
| Mức tải | 50, 100, 200, 300 lượt/giây. Mỗi mức tăng dần trong 10 giây, giữ 2 phút, rồi nghỉ 25 giây |
| Thao tác | Xem khách hàng 40%, tìm theo CCCD 15%, sửa 15%, tìm theo từ khoá 10%, lật trang 10%, thêm mới 10%. Một lượt sửa gồm 2 request: sửa rồi đọc lại |
| Kiểm tra | Mọi response đều được kiểm tra đúng/sai, không chỉ đo thời gian |
| Ngưỡng đạt | p95 dưới 300 ms (xem, tìm theo CCCD) hoặc 500 ms (thao tác còn lại), không có request lỗi, không bỏ lượt nào. Ngưỡng là giả định, đề bài không quy định |
| Dữ liệu | Khoảng 4.400 khách hàng lúc bắt đầu, 12.200 lúc kết thúc (bài test tự thêm mới) |
| Máy đo | Laptop Intel Core i5-5200U (2 nhân, 4 luồng), RAM 8 GB. App, PostgreSQL, Redis và k6 chạy chung trên máy này |

Chạy lại từ thư mục gốc của project, khi app đang chạy bằng Docker:

```bash
k6() { docker run --rm --network host --env-file infra/.env -v "$PWD/k6:/k6:ro" "${@:2}" grafana/k6 run "/k6/$1"; }

k6 data/seed-customers.js -e TOTAL=4000             # tạo khách hàng mẫu
k6 customer/load.js -e RATE=200 -e DURATION=2m      # đổi RATE để thử mức khác
```

Xem biểu đồ trong lúc chạy ở `http://localhost:3000/d/core-banking-admin`.

### Kết quả

| | 50 lượt/giây | 100 lượt/giây | 200 lượt/giây | 300 lượt/giây |
|---|---:|---:|---:|---:|
| Request/giây app xử lý | 58 | 115 | 230 | 318 |
| p95 mọi request | 28,6 ms | 28,3 ms | 46,1 ms | **2.330 ms** |
| p99 mọi request | 41,9 ms | 42,4 ms | 175,5 ms | **3.440 ms** |
| p95 xem khách hàng | 11,0 ms | 8,4 ms | 22,9 ms | **2.120 ms** |
| p95 tìm theo từ khoá | 45,3 ms | 44,1 ms | 99,9 ms | **2.650 ms** |
| Request lỗi | 0 | 0 | 0 | 0 |
| Lượt k6 phải bỏ vì app không theo kịp | 0 | 0 | 0 | **2.551** |
| CPU cả máy, trung bình | 47% | 43% | 61% | **99%** |
| Kết nối DB đang dùng, cao nhất (tối đa 10) | 1 | 3 | 5 | **10** |
| Request đang chờ kết nối DB, trung bình | 0 | 0 | 0 | **249** |
| Thời gian chờ mỗi lần lấy kết nối DB | 0,01 ms | 0,01 ms | 2,0 ms | **394 ms** |
| Đạt ngưỡng | Có | Có | Có | **Không** |

Bốn bậc trên biểu đồ request/giây là 4 mức tải. Ở bậc cuối, p95 vượt hẳn 2 đường ngưỡng:

![Dashboard tổng quan trong lúc load test](docs/images/load-test/tong-quan.png)

| Kết nối database | CPU |
|---|---|
| ![Số kết nối DB đang dùng và đang chờ](docs/images/load-test/ket-noi-db.png) | ![CPU của app và của cả máy](docs/images/load-test/cpu.png) |
| Ở mức 300, cả 10 kết nối đều bận và có tới 289 request xếp hàng | CPU cả máy chạm 100% cùng lúc đó |

### Vì sao nghẽn ở 300 lượt/giây

1. CPU của máy đã hết. Trên tổng 400% (4 luồng), PostgreSQL dùng khoảng 178%, app 141%, k6 48%.
2. Truy vấn chậm đi vì thiếu CPU, nên mỗi kết nối DB bị giữ lâu hơn: từ 2,5 ms (mức 100) lên 14,1 ms.
3. Pool chỉ có 10 kết nối (mặc định của Hikari) nên cạn. App chạy Virtual Threads, nhận mọi request vào cùng lúc, nên phần dư dồn lại ở hàng chờ.
4. Mỗi request lấy kết nối 2 lần, mỗi lần chờ 394 ms. Cộng lại gần bằng thời gian phản hồi trung bình là 795 ms: **gần như toàn bộ thời gian là chờ, không phải xử lý**.

### Vấn đề hiện tại và hướng tối ưu

Xếp theo thứ tự nên làm. Các hướng này **chưa được áp dụng** vào app.

| # | Vấn đề | Số liệu | Hướng tối ưu |
|---|---|---|---|
| 1 | Tìm theo từ khoá phải đọc cả bảng `customers`, vì `LIKE '%từ khoá%'` không dùng được index thường. Càng nhiều khách hàng càng chậm | 18,1 ms mỗi câu trên 12.210 khách hàng. Các API tìm kiếm chiếm 51–59% tổng thời gian truy vấn ở mức 50 và 100 | Index `GIN` với extension `pg_trgm` trên `lower(full_name)`, `lower(email)`, `lower(phone)`. Thử trên bản sao database: còn **0,9 ms** |
| 2 | Request nào cũng phải hỏi DB xem phiên đăng nhập còn hiệu lực không (`existsActiveSession`), nên tốn gấp đôi lượt lấy kết nối | 638 lượt lấy kết nối mỗi giây cho 318 request/giây | Lưu trạng thái phiên vào Redis bằng `RedisAsideService`. Phải xoá key khi đăng xuất, khóa admin, xoá khách hàng để vẫn có hiệu lực ngay |
| 3 | Thêm và sửa khách hàng luôn đọc lại tỉnh/thành và loại khách hàng từ DB, dù gần như không đổi | 139 truy vấn mỗi giây ở mức 300 | Cache 2 danh mục này |
| 4 | Khi quá tải, app nhận hết request rồi để chờ, nên ai cũng chậm, kể cả API nhẹ như xem khách hàng | Tới 289 request chờ cùng lúc | Giới hạn số request xử lý đồng thời, phần dư trả lỗi 503 sớm |
| 5 | Lật trang dùng `OFFSET` kèm `count(*)`, trang càng sâu đọc càng nhiều dòng | Trang 61: 3,9 ms, cộng 1,9 ms để đếm | Chưa gấp. Khi dữ liệu lớn, chuyển sang phân trang theo `id` |

Trong ảnh dưới, `existsActiveSession` đứng đầu không phải vì câu SQL chậm (chỉ 0,8 ms ở mức 50) mà vì nó là truy vấn đầu tiên của mỗi request, nên gánh luôn thời gian chờ kết nối. `findAll`, dùng cho các API tìm kiếm, mới là truy vấn nặng nhất:

![10 truy vấn chậm nhất](docs/images/load-test/truy-van-cham.png)

- **Chưa nên tăng số kết nối của pool.** CPU đã hết, thêm kết nối chỉ làm nhiều truy vấn giành CPU hơn. Làm mục 1 và 2 trước rồi đo lại.
- **Với mục 1:** test chạy trên H2, không có `pg_trgm`, nên file migration này phải để ở thư mục chỉ PostgreSQL đọc.
- Sau mỗi thay đổi, chạy lại mức 300 và so với bảng kết quả ở trên.

### Giới hạn của phép đo

- k6, app và PostgreSQL giành chung CPU, nên mức 200 lượt/giây là của laptop này. Máy chủ thật phải đo lại, với k6 chạy ở máy khác.
- Mỗi mức mới chạy 1 lần, và dữ liệu tăng dần nên mức sau chạy trên bảng lớn hơn mức trước.
- Mới đo API khách hàng. Nộp, rút, chuyển khoản có khóa dòng tài khoản nên có thể nghẽn ở chỗ khác, chưa được đo.

## Dữ liệu mẫu

Sau khi app đã chạy, nạp dữ liệu mẫu bằng một lệnh trong thư mục `infra/`:

```bash
docker compose run --rm data-init
```

Lệnh này dùng được cả khi app chạy trong Docker lẫn khi app chạy bằng IDE / mvnw với DB trong Docker. App vừa bật thì lệnh tự chờ tối đa 1 phút để app tạo xong bảng và admin khai báo trong `.env`.

- Chỉ nạp khi bảng `customers` còn trống. Đã có khách hàng thì lệnh báo `The customers table already has data` và không thay đổi gì.
- Nạp trong 1 transaction: lỗi giữa chừng thì không để lại dữ liệu dở dang.
- Chỉ dùng ở máy dev, vì mật khẩu của admin mẫu được công khai ở dưới.

Nạp lại từ đầu (**XOÁ** toàn bộ data đang có):

```bash
docker compose down -v
docker compose up -d --build
docker compose run --rm data-init
```

| File | Nội dung |
|---|---|
| `init.sh` | Chờ app tạo xong bảng, kiểm tra DB trống, chạy các file `.sql` theo thứ tự |
| `01_admins.sql` | 3 admin, 5 phiên đăng nhập cũ |
| `02_customers.sql` | 10 khách hàng chính: đăng nhập, 30 phiên đăng nhập cũ, 10 tài khoản |
| `03_customers_bulk.sql` | 500 khách hàng phụ ở đủ 34 tỉnh/thành, mỗi người 1 tài khoản, không có đăng nhập |
| `04_account_status_history.sql` | 32 lần khóa, mở khóa, đóng tài khoản |
| `05_transactions.sql` | 10.000 giao dịch của 10 tài khoản chính (gồm 2.400 lệnh chuyển khoản), 723 giao dịch của tài khoản phụ |

Giao dịch trải trong 365 ngày tính tới lúc nạp, nên ngay sau khi nạp, thống kê theo ngày, tuần, tháng, năm đều có số liệu. Phí, hạn mức và số dư theo đúng quy tắc của app: số dư mỗi tài khoản bằng tổng các giao dịch của nó.

### 10 khách hàng chính

#### Thông tin đăng nhập

Khách hàng đăng nhập bằng username và mật khẩu qua `POST /auth/login`:

| Khách hàng | Username | Mật khẩu | Mã tài khoản |
|---|---|---|---|
| Nguyễn Văn An | `nguyenvanan` | `Khachhang@123` | 1 |
| Trần Thị Bình | `tranthibinh` | `Khachhang@123` | 2 |
| Lê Hoàng Cường | `lehoangcuong` | `Khachhang@123` | 3 |
| Phạm Thị Dung | `phamthidung` | `Khachhang@123` | 4 |
| Hoàng Minh Đức | `hoangminhduc` | `Khachhang@123` | 5 |
| Vũ Thị Hạnh | `vuthihanh` | `Khachhang@123` | 6 |
| Đặng Quốc Khánh | `dangquockhanh` | `Khachhang@123` | 7 |
| Bùi Thị Lan | `buithilan` | `Khachhang@123` | 8 |
| Đỗ Thành Nam | `dothanhnam` | `Khachhang@123` | 9 |
| Ngô Thị Oanh | `ngothioanh` | `Khachhang@123` | 10 |

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "nguyenvanan", "password": "Khachhang@123", "osType": "WEB"}'
```

Lấy `accessToken` trong response, gửi ở header `Authorization: Bearer <accessToken>` của các request sau. Các API khách hàng gọi được: xem [Xác thực và phân quyền](#xác-thực-và-phân-quyền).

500 khách hàng phụ chưa có đăng nhập. Muốn dùng thì đăng ký qua `POST /auth/register` bằng `cusNo`, `cccd`, `phone` của khách hàng đó (admin xem được qua `GET /customers`).

#### Thông tin khách hàng

Email là `<username>@example.com`.

| Mã tài khoản | Họ tên | Mã khách hàng | CCCD | Điện thoại | Tỉnh/thành |
|---|---|---|---|---|---|
| 1 | Nguyễn Văn An | `790000000001` | `079090000001` | `0901000001` | TP. Hồ Chí Minh |
| 2 | Trần Thị Bình | `010000000002` | `001192000002` | `0901000002` | Hà Nội |
| 3 | Lê Hoàng Cường | `480000000003` | `048088000003` | `0901000003` | Đà Nẵng |
| 4 | Phạm Thị Dung | `310000000004` | `031199000004` | `0901000004` | Hải Phòng |
| 5 | Hoàng Minh Đức | `920000000005` | `092085000005` | `0901000005` | Cần Thơ |
| 6 | Vũ Thị Hạnh | `750000000006` | `075194000006` | `0901000006` | Đồng Nai |
| 7 | Đặng Quốc Khánh | `460000000007` | `046201000007` | `0901000007` | Huế |
| 8 | Bùi Thị Lan | `220000000008` | `022191000008` | `0901000008` | Quảng Ninh |
| 9 | Đỗ Thành Nam | `400000000009` | `040079000009` | `0901000009` | Nghệ An |
| 10 | Ngô Thị Oanh | `680000000010` | `068196000010` | `0901000010` | Lâm Đồng |

#### Tài khoản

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

Đăng nhập qua `POST /auth/admin/login`. Admin khai báo trong `.env` vẫn được tạo như bình thường.

| Username | Mật khẩu | Trạng thái |
|---|---|---|
| `admin.vanhanh` | `Admin@12345` | ACTIVE |
| `admin.kiemsoat` | `Admin@12345` | ACTIVE |
| `admin.nghiviec` | `Admin@12345` | LOCKED, đăng nhập trả `401` |
