# k6: kiểm thử API

Chỉ chạy trên môi trường dev/test: dữ liệu mẫu ở lại trong database cho tới khi [dọn](#dọn-dữ-liệu-mẫu).

```text
k6/
├── functional.js            Chạy được: kiểm thử đúng/sai, mọi module
├── customer/                Module khách hàng
│   ├── create.js            Thêm
│   ├── update.js            Admin sửa thông tin
│   ├── delete.js            Xoá
│   ├── search.js            Xem, tìm kiếm, phân trang
│   └── load.js              Chạy được: nhiều request cùng lúc trên dữ liệu lớn
├── report/                  Module báo cáo
│   ├── README.md            Kết quả đo xuất file, có và không có giới hạn
│   └── load.js              Chạy được: thời gian export Excel/PDF và ảnh hưởng tới API khác
├── data/                    Tạo dữ liệu
│   ├── customer.js          Sinh khách hàng mẫu, không trùng nhau
│   ├── user.js              Khách hàng đã đăng nhập
│   ├── seed-customers.js    Chạy được: tạo số lượng lớn khách hàng
│   └── cleanup.sql          Xoá mọi khách hàng mẫu
└── lib/                     Dùng chung: gửi request, danh sách API, hàm kiểm tra
```

## Chạy

App phải đang chạy. Chạy từ thư mục gốc của project, tài khoản admin lấy từ `infra/.env`:

```bash
k6() { docker run --rm --network host --env-file infra/.env -v "$PWD/k6:/k6:ro" "${@:2}" grafana/k6 run "/k6/$1"; }

k6 functional.js                          # đúng/sai, vài giây
k6 data/seed-customers.js -e TOTAL=10000  # tạo 10.000 khách hàng
k6 customer/load.js -e RATE=50            # tải trên dữ liệu đó
k6 report/load.js -e VUS=4 -e FORMAT=PDF  # 4 người export PDF cùng lúc, 1 phút
```

| Script | Biến | Mặc định | Ý nghĩa |
|---|---|---|---|
| mọi script | `BASE_URL` | `http://localhost:8080` | Địa chỉ app |
| `functional.js` | `MODULE` | tất cả | Chỉ chạy một số module, vd `customer` |
| `seed-customers.js` | `TOTAL` | 10000 | Số khách hàng tạo thêm |
| `seed-customers.js` | `VUS` | 20 | Số luồng tạo cùng lúc |
| `customer/load.js` | `RATE` | 50 | Số lượt mỗi giây |
| `customer/load.js` | `DURATION` | 1m | Thời gian giữ tải, sau 10 giây tăng dần |
| `report/load.js` | `VUS` | 1 | Số người export cùng lúc |
| `report/load.js` | `FORMAT` | PDF | `PDF` hoặc `EXCEL` |
| `report/load.js` | `FROM`, `TO` | cả năm 2026 | Kỳ báo cáo |

## Đọc kết quả

- Exit code `0` là đạt, `99` là có ngưỡng không đạt.
- `checks`: mọi kiểm tra đúng/sai, phải đạt 100%, kể cả khi chạy tải.
- `dropped_iterations` khác 0: app không theo kịp `RATE`.
- `report/load.js`: `{scenario:idle}` là API tìm khách hàng khi chưa có export, `{scenario:busy}` là chính API đó trong lúc export, `{scenario:export}` là thời gian export.
- `http_req_duration{op:...}`: thời gian phản hồi từng thao tác. Ngưỡng p95 trong `customer/load.js` là giả định ban đầu, thay bằng yêu cầu thật khi có.

## Dọn dữ liệu mẫu

Xoá hẳn khách hàng có email `@k6.test` cùng tài khoản và đăng nhập của họ:

```bash
docker exec -i corebanking-db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < k6/data/cleanup.sql
```
