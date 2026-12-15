# Báo cáo đo hiệu năng: xuất báo cáo tài chính

Đo `GET /reports/financial/export` để trả lời: khi app chạy trên Virtual Threads, nhiều người cùng xuất file có làm chậm các API khác không, và có cần giới hạn số lượt xuất chạy cùng lúc không?

**Kết luận: cần giới hạn.** Không giới hạn thì p95 của API khác tăng từ 24 ms lên 605 ms, mà số file xuất được mỗi giây còn ít hơn. Vì vậy app đặt mặc định `app.report.max-concurrent-exports=2`.

## Thông tin bài test

Tình huống mô phỏng: 8 nhân viên cùng xuất báo cáo cả năm, đúng lúc những người khác đang tra cứu khách hàng. Bài test xem người tra cứu có bị chậm không.

| Thông tin | Giá trị |
|---|---|
| Công cụ, script | k6, [`load.js`](load.js) |
| API được đo | `GET /reports/financial/export` (xuất file), `GET /customers?page=1&size=20` (API khác, để xem có bị ảnh hưởng) |
| Người xuất file | 8 người cùng lúc, có file xong là xuất tiếp ngay |
| File xuất | PDF, kỳ 01/01/2026 – 31/12/2026, 9 trang, khoảng 42 KB |
| Tải lên API khác | 20 lượt/giây, giữ đều suốt bài test |
| Thời gian | 1 phút mỗi lần chạy |
| Dữ liệu | [Dữ liệu mẫu](../../README.md#dữ-liệu-mẫu): 10.723 giao dịch, trong đó 8.091 giao dịch được tính vào báo cáo |
| Máy đo | Laptop Intel Core i5-5200U (2 nhân, 4 luồng), RAM 8 GB. App, PostgreSQL và k6 chạy chung trên máy này |
| Số lần chạy | 2 lần sau mỗi lần khởi động app. Lần 1 để JVM nóng máy, **so sánh bằng lần 2** |

Mỗi lần chạy chia làm 2 đoạn, nhờ đó so được cùng một API khi có và không có người xuất file:

| Đoạn | Người tra cứu khách hàng | Người xuất file |
|---|---|---|
| 30 giây đầu (`idle`) | 20 lượt/giây | Chưa có |
| 30 giây sau (`busy`, `export`) | 20 lượt/giây | 8 người |

Đạt khi: không có request lỗi, p95 của API khác dưới 300 ms, p95 xuất file dưới 3 giây. Các ngưỡng này là giả định, đề bài không quy định. p95 là mức mà 95% request nhanh hơn hoặc bằng.

## Hai cấu hình được so sánh

| | Virtual Threads | Số lượt xuất chạy cùng lúc |
|---|---|---|
| **B** | Bật (`spring.threads.virtual.enabled=true`) | Không giới hạn (`app.report.max-concurrent-exports=-1`) |
| **C** (mặc định của app) | Bật | Tối đa 2, lượt tiếp theo phải chờ |

## Kết quả

| Lần 2 | B: không giới hạn | C: giới hạn 2 |
|---|---:|---:|
| `GET /customers` lúc chưa xuất file, p95 | 19,6 ms | 22,4 ms |
| `GET /customers` trong lúc xuất file, trung vị | 194,8 ms | **11,7 ms** |
| `GET /customers` trong lúc xuất file, p95 | 604,6 ms | **24,2 ms** |
| `GET /customers` trong lúc xuất file, chậm nhất | 1.090 ms | **63,9 ms** |
| Xuất 1 file, trung vị | 358,6 ms | 354,7 ms |
| Xuất 1 file, p95 | 724,9 ms | **487,8 ms** |
| Số file trong 30 giây | 594 (19,8 file/giây) | **658 (21,9 file/giây)** |
| Request lỗi | 0 | 0 |
| Đạt ngưỡng | **Không**: API khác vượt 300 ms | **Có** |

<details>
<summary>Lần 1 (JVM chưa nóng máy)</summary>

| Lần 1 | B: không giới hạn | C: giới hạn 2 |
|---|---:|---:|
| `GET /customers` lúc chưa xuất file, p95 | 37,7 ms | 77,6 ms |
| `GET /customers` trong lúc xuất file, trung vị | 313,1 ms | 33,6 ms |
| `GET /customers` trong lúc xuất file, p95 | 1.700 ms | 66,7 ms |
| `GET /customers` trong lúc xuất file, chậm nhất | 3.920 ms | 166,2 ms |
| Xuất 1 file, trung vị | 441,8 ms | 782,6 ms |
| Xuất 1 file, p95 | 948,2 ms | 1.340 ms |
| Số file trong 30 giây | 472 | 281 |
| Lượt gọi k6 phải bỏ vì app không theo kịp | 20 | 0 |

</details>

## Giải thích

Virtual thread chạy trên một số ít thread nền, mặc định bằng số luồng CPU (máy đo là 4). Nó nhường chỗ khi chờ I/O (DB, mạng), nhưng không nhường khi đang tính toán. Dựng PDF và Excel chủ yếu là tính toán, nên ở cấu hình B, 8 lượt xuất chiếm hết các thread nền, và một request chỉ cần vài ms cũng phải xếp hàng sau chúng.

Ở cấu hình C chỉ 2 lượt xuất được chạy, nên luôn còn thread nền cho API khác. Các lượt còn lại chờ mà không tốn CPU.

Giới hạn đặt bằng `@ConcurrencyLimit` ở `ExportFinancialReportServiceImpl`. Khi đổi server, chọn số nhỏ hơn số luồng CPU.

## Giới hạn của phép đo

- Chưa đo app khi tắt Virtual Threads, nên báo cáo này không kết luận Virtual Threads nhanh hơn hay chậm hơn thread thường.
- Số tuyệt đối chỉ đúng với máy đo. Phần có ý nghĩa là chênh lệch giữa B và C.

## Chạy lại

Từ thư mục gốc của project, chạy app với cấu hình cần đo:

```bash
# B
APP_REPORT_MAX_CONCURRENT_EXPORTS=-1 ./mvnw spring-boot:run -Dspring-boot.run.optimizedLaunch=false
# C
./mvnw spring-boot:run -Dspring-boot.run.optimizedLaunch=false
```

`optimizedLaunch=false` để JVM tối ưu đầy đủ như khi chạy thật. Ở terminal khác, chạy 2 lần và lấy lần 2 (hàm `k6` xem ở [README của k6](../README.md#chạy)):

```bash
k6 report/load.js -e VUS=8
```
