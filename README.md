# Core banking api

REST API mô phỏng nghiệp vụ lõi ngân hàng: quản lý khách hàng và tài khoản, nộp/rút tiền, chuyển khoản, thống kê và báo cáo tài chính.

Tech stack: Java 21, Spring Boot 4.2, PostgreSQL 18, Flyway, Docker.

## Thư viện sử dụng

Ngoài Spring Boot và các thư viện database (PostgreSQL driver, H2, Flyway), project dùng thêm:

| Thư viện | Phiên bản | Dùng ở |
|---|---|---|
| Spring Security, OAuth2 Resource Server | theo Spring Boot | Xác thực bằng JWT: `core/config/SecurityConfig`, `core/config/JwtConfig`, `core/security/`, `auth/` |
| springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) | 3.3.0 | Mọi controller, `core/config/OpenApiConfig` |
| Apache POI (`poi-ooxml`) | 6.0.1 | `report/exporters/ExcelFinancialReportExporter` |
| OpenPDF (`openpdf`) | 3.0.8 | `report/exporters/PdfFinancialReportExporter` |
| OpenPDF fonts (`openpdf-fonts-extra`) | 3.0.8 | Font nhúng vào file PDF |
| Lombok | 1.18.48 | Entity, DTO, service Giúp cho việc giảm thời gian code lặp code như các phương thức get set|

## Cấu trúc thư mục

Mã nguồn chia theo **nghiệp vụ** (package by feature): mỗi module chứa đủ controller, service, DTO của nghiệp vụ đó. `core/` share code các module cùng dùng (entity, repository, config, service, xử lý lỗi).

```text
mini-core-banking-api/
├── infra/                          Docker: Dockerfile, docker-compose.yml, .env.example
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
| `exporters/` | Xuất dữ liệu ra file, vd báo cáo tài chính sang Excel và PDF |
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
| `repositories/` | Spring Data JPA repository. `view/` là các interface nhận kết quả truy vấn tổng hợp (`GROUP BY`) |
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
| `auth/` | Khách hàng tự đăng ký tài khoản đăng nhập, đăng nhập, refresh token, đăng xuất. Đăng nhập, refresh token, đăng xuất cho admin | `/auth`, `/auth/admin` |
| `account/` | Khách hàng: tạo mới (tự sinh mã khách hàng `cusNo`), cập nhật, xoá mềm, tìm kiếm. Tài khoản: mở, đổi hạn mức giao dịch và trạng thái (khóa/mở khóa), đóng, tìm kiếm. Danh mục 34 tỉnh/thành | `/customers`, `/accounts`, `/provinces` |
| `payment/` | Nộp tiền, rút tiền, chuyển khoản giữa 2 tài khoản, tính phí giao dịch, tra cứu lịch sử giao dịch | `/transactions` |
| `report/` | Thống kê tài khoản theo hạng số dư, khách hàng theo tỉnh và vùng miền. Báo cáo tài chính theo kỳ, xuất file Excel/PDF | `/statistics`, `/reports` |
| `schedule/` | Giao dịch định kỳ: job tự động trừ phí duy trì tài khoản hàng tháng | Không có, chạy nền |

Request, response và quy tắc của từng API: xem [Tài liệu API](#tài-liệu-api).

## Tài liệu API

Khi app đang chạy, Swagger UI ở `http://localhost:8080/swagger-ui.html`, gọi thử được API ngay trên trình duyệt. Chọn nhóm API ở ô **Select a definition** góc trên bên phải:

| Nhóm | Gồm | OpenAPI JSON |
|---|---|---|
| User - Khách hàng | Đăng ký, đăng nhập, refresh, đăng xuất của khách hàng, `/auth/me`, `/provinces` | `/v3/api-docs/user` |
| Admin - Quản trị | `/auth/admin/*`, `/auth/me` và mọi API nghiệp vụ | `/v3/api-docs/admin` |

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
| Không cần đăng nhập | `/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/admin/login`, `/auth/admin/refresh`, Swagger UI, `/actuator/health` |
| `USER` (khách hàng) và `ADMIN` | `GET /auth/me`, `GET /provinces` |
| Chỉ `USER` | `POST /auth/logout`, `POST /accounts/{id}/lock`, `POST /accounts/{id}/unlock` |
| Chỉ `ADMIN` | `POST /auth/admin/logout` và mọi endpoint còn lại |

Trừ khóa và mở khóa tài khoản, các API nghiệp vụ chưa kiểm tra tài khoản có thuộc về người gọi hay không, nên chưa mở cho `USER`.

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
- Swagger UI và `/actuator/health` không phải controller của project nên vẫn khai báo theo URL, ở `INFRA_PATHS` trong `SecurityConfig`.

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
| Chu kỳ báo cáo (`groupBy`) | `DAY`, `WEEK` (thứ Hai – Chủ nhật), `MONTH` (tháng dương lịch) |
| Định dạng file (`format`) | `EXCEL` (.xlsx), `PDF` |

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
| GET | `/auth/me` | Xem người đang đăng nhập | 200 |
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
| GET | `/statistics/accounts/by-tier` | Thống kê tài khoản theo hạng | 200 |
| GET | `/statistics/customers/by-location` | Thống kê khách hàng theo địa bàn | 200 |
| GET | `/reports/financial` | Báo cáo tài chính (JSON) | 200 |
| GET | `/reports/financial/export` | Tải báo cáo tài chính (Excel/PDF) | 200 |

### Xác thực (`/auth`)

| Token | Thời hạn | Ghi chú |
|---|---|---|
| Access token | 15 phút (`app.auth.access-token-ttl`) | JWT ký HS512 (HMAC-SHA512) bằng `JWT_SECRET`, tối thiểu 64 byte |
| Refresh token | Tính từ lúc đăng nhập, refresh không gia hạn thêm. Khách hàng: 7 ngày (`app.auth.refresh-token-ttl`). Admin: 12 giờ (`app.auth.admin-refresh-token-ttl`) | Chuỗi ngẫu nhiên, dùng được 1 lần. DB chỉ lưu SHA-256 |

- Mỗi lần đăng nhập mở một phiên riêng (1 dòng trong `user_devices` với khách hàng, `admin_devices` với admin), nên đăng nhập được trên nhiều thiết bị cùng lúc.
- Mỗi request đều kiểm tra phiên trong DB: đăng xuất, khóa admin (`admin_status = 'LOCKED'`) hay xoá khách hàng có hiệu lực ngay, không chờ access token hết hạn.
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

#### `GET /auth/me`: người đang đăng nhập

Trả cùng định dạng như response đăng ký. Với admin chỉ có `username` và `role`.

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

Trả lệnh chuyển khoản theo cùng định dạng như response khi tạo. Không tìm thấy: `404 Transfer ID not found`.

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

#### `GET /statistics/accounts/by-tier`: tài khoản và giao dịch theo hạng

- Gom các tài khoản chưa đóng (`ACTIVE`, `LOCKED`) theo hạng của số dư hiện tại, kèm tổng số giao dịch của các tài khoản trong từng hạng.
- Tài khoản `CLOSED` không được tính: số dư của chúng luôn bằng 0, nếu tính sẽ làm phình hạng `LOW`.
- Luôn trả đủ 3 hạng; hạng không có tài khoản thì số lượng bằng 0. `maxBalance` của hạng cao nhất là `null`.

```json
{
  "tiers": [
    { "tier": "LOW", "minBalance": 0, "maxBalance": 10000000, "accountCount": 1, "transactionCount": 2 },
    { "tier": "MEDIUM", "minBalance": 10000000, "maxBalance": 100000000, "accountCount": 0, "transactionCount": 0 },
    { "tier": "HIGH", "minBalance": 100000000, "maxBalance": null, "accountCount": 1, "transactionCount": 3 }
  ],
  "totalAccounts": 2,
  "totalTransactions": 5
}
```

#### `GET /statistics/customers/by-location`: khách hàng theo địa bàn

Số khách hàng (không tính khách hàng đã xoá) theo vùng miền, trong mỗi vùng chia tiếp theo tỉnh/thành. Luôn trả đủ 3 vùng và 34 tỉnh/thành; trong mỗi vùng, tỉnh đông khách hàng nhất đứng trước.

Ví dụ, rút gọn còn 2 tỉnh mỗi vùng:

```json
{
  "totalCustomers": 2,
  "regions": [
    {
      "region": "NORTH",
      "customerCount": 1,
      "provinces": [
        { "code": "01", "name": "Hà Nội", "customerCount": 1 },
        { "code": "04", "name": "Cao Bằng", "customerCount": 0 }
      ]
    },
    {
      "region": "CENTRAL",
      "customerCount": 0,
      "provinces": [
        { "code": "38", "name": "Thanh Hóa", "customerCount": 0 },
        { "code": "40", "name": "Nghệ An", "customerCount": 0 }
      ]
    },
    {
      "region": "SOUTH",
      "customerCount": 1,
      "provinces": [
        { "code": "79", "name": "TP. Hồ Chí Minh", "customerCount": 1 },
        { "code": "75", "name": "Đồng Nai", "customerCount": 0 }
      ]
    }
  ]
}
```

### Báo cáo tài chính (`/reports`)

#### `GET /reports/financial`: báo cáo tài chính theo kỳ

| Tham số | Bắt buộc | Mô tả |
|---|---|---|
| `fromDate` | Có | Ngày đầu kỳ |
| `toDate` | Có | Ngày cuối kỳ, tính trọn ngày. Kỳ dài tối đa 366 ngày |
| `groupBy` | Không | Chu kỳ của phần xu hướng: `DAY` (mặc định), `WEEK`, `MONTH` |

| Phần | Nội dung |
|---|---|
| `balance` | Tổng số dư toàn hệ thống đầu kỳ (`openingBalance`) và cuối kỳ (`closingBalance`), chênh lệch (`netChange`), số tài khoản đang mở cuối kỳ (`accountCount`), phân bố số dư cuối kỳ theo hạng (`tiers`) |
| `transactions` | Số giao dịch trong kỳ, tổng tiền vào (`totalInflow` = `DEPOSIT` + `TRANSFER_IN`), tổng tiền ra (`totalOutflow` = `WITHDRAW` + `TRANSFER_OUT` + `MAINTENANCE_FEE`, chưa gồm phí giao dịch), tổng phí giao dịch đã thu (`totalFee`, không gồm phí duy trì), chi tiết theo từng loại giao dịch (`byType`) |
| `trend` | Mỗi chu kỳ: số giao dịch, tiền vào, tiền ra, phí, và `netFlow` = tiền vào − tiền ra − phí. Có đủ mọi chu kỳ trong kỳ (chu kỳ không có giao dịch thì bằng 0); chu kỳ đầu và cuối bị cắt theo ngày đầu và cuối kỳ |

Số dư cuối kỳ được suy ra từ số dư hiện tại trừ đi các giao dịch sau kỳ, còn số dư đầu kỳ bằng số dư cuối kỳ trừ dòng tiền ròng trong kỳ. Nhờ vậy báo cáo dựng được cho bất kỳ kỳ nào mà không cần lưu ảnh chụp số dư hằng ngày.

Ví dụ `GET /reports/financial?fromDate=2026-12-01&toDate=2026-12-31&groupBy=WEEK`, rút gọn còn 3 chu kỳ đầu của `trend`:

```json
{
  "fromDate": "2026-12-01",
  "toDate": "2026-12-31",
  "groupBy": "WEEK",
  "generatedAt": "2026-12-15T00:33:01.742836613",
  "balance": {
    "openingBalance": 0.00,
    "closingBalance": 119148000.50,
    "netChange": 119148000.50,
    "accountCount": 2,
    "tiers": [
      { "tier": "LOW", "minBalance": 0, "maxBalance": 10000000, "accountCount": 1, "totalBalance": 2150000.50 },
      { "tier": "MEDIUM", "minBalance": 10000000, "maxBalance": 100000000, "accountCount": 0, "totalBalance": 0.00 },
      { "tier": "HIGH", "minBalance": 100000000, "maxBalance": null, "accountCount": 1, "totalBalance": 116998000.00 }
    ]
  },
  "transactions": {
    "transactionCount": 5,
    "totalInflow": 122150000.50,
    "totalOutflow": 3000000.00,
    "totalFee": 2000.00,
    "byType": [
      { "transactionType": "DEPOSIT", "transactionCount": 2, "totalAmount": 120150000.50, "totalFee": 0.00 },
      { "transactionType": "WITHDRAW", "transactionCount": 1, "totalAmount": 1000000.00, "totalFee": 1000.00 },
      { "transactionType": "TRANSFER_IN", "transactionCount": 1, "totalAmount": 2000000.00, "totalFee": 0.00 },
      { "transactionType": "TRANSFER_OUT", "transactionCount": 1, "totalAmount": 2000000.00, "totalFee": 1000.00 },
      { "transactionType": "MAINTENANCE_FEE", "transactionCount": 0, "totalAmount": 0.00, "totalFee": 0.00 }
    ]
  },
  "trend": [
    { "periodStart": "2026-12-01", "periodEnd": "2026-12-06", "transactionCount": 0, "inflow": 0.00, "outflow": 0.00, "totalFee": 0.00, "netFlow": 0.00 },
    { "periodStart": "2026-12-07", "periodEnd": "2026-12-13", "transactionCount": 0, "inflow": 0.00, "outflow": 0.00, "totalFee": 0.00, "netFlow": 0.00 },
    { "periodStart": "2026-12-14", "periodEnd": "2026-12-20", "transactionCount": 5, "inflow": 122150000.50, "outflow": 3000000.00, "totalFee": 2000.00, "netFlow": 119148000.50 }
  ]
}
```

| Status | `message` |
|---|---|
| 400 | `fromDate: From date is required`, `toDate: To date is required` |
| 400 | `fromDate must be before or equal to toDate` |
| 400 | `Report period must not exceed 366 days` |

#### `GET /reports/financial/export`: tải báo cáo tài chính

Nhận cùng tham số như `GET /reports/financial`, thêm `format` (bắt buộc): `EXCEL` hoặc `PDF`. Trả về file tải xuống (`Content-Disposition: attachment`) có cùng nội dung với báo cáo JSON.

| `format` | `Content-Type` | Tên file |
|---|---|---|
| `EXCEL` | `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` | `financial-report_2026-12-01_2026-12-31.xlsx`, gồm 2 sheet "Tổng quan" và "Xu hướng giao dịch" |
| `PDF` | `application/pdf` | `financial-report_2026-12-01_2026-12-31.pdf` |

```bash
curl -OJ -H "Authorization: Bearer $TOKEN" "http://localhost:8080/reports/financial/export?fromDate=2026-12-01&toDate=2026-12-31&format=PDF"
```

Lỗi giống `GET /reports/financial`, thêm `400 format: is required` khi thiếu `format` và `400 format: invalid value` khi `format` không phải `EXCEL` hay `PDF`.
