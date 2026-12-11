# Gợi ý chấm và vấn đáp – Đề số 14 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_14.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1, 2 | Tầng 1 lõi: tầng service + truy vấn dữ liệu; Tầng 1 chọn thêm: Security (chỉ chủ sở hữu được sửa) | `BookingServiceImpl.cancelBooking`, `hasUnsettledPayment` (JDBC sang bảng `payments`), `getPendingBooking` (README mục 1) |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `ErrorCode` (CommonDTO) |
| B | Tầng 3 – C2.7 Kiến trúc nhiều dịch vụ (giao dịch phân tán, nhất quán cuối cùng) + B2 Event-driven (Saga, bù trừ) | `rollbackBooking`, `MarketingGrpcClient.releasePromotion`, `BookingTimeoutScheduler`, `PaymentEventConsumer.onPaymentFailed`, báo cáo 5.4 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-1 | Lấy đơn đầu tiên tìm được thay vì đơn mới nhất | Trả BK1 thay vì BK2 |
| A-3 | Kiểm trạng thái trước kiểm chủ đơn | user_h biết được trạng thái đơn của người khác. Thứ tự kiểm tra cũng là bảo mật |
| A-5 | Quên `hasUnsettledPayment` | Nhả ghế khi VNPay có thể vẫn trừ tiền khách |
| A-6 | Coi mọi payment VNPAY là chưa đối soát | BK2 (FAILED) không hủy được |
| B-2 | Không kiểm tra trạng thái trước | Trả voucher hai lần → `slots` tăng sai (trong lời giải đúng, Marketing lũy đẳng nên vẫn 5, nhưng claim và trạng thái bị ghi lại) |
| B-3 | Kiểm `unsettled` sau khi đã xóa claim | Mất claim B1 |
| B-4 | `try/catch` rồi chỉ log (giống source) | `pending=[]`, lượt voucher mất vĩnh viễn |
| B-4 | Để ngoại lệ gRPC làm hỏng cả `rollbackBooking` | Đơn không hủy được chỉ vì Marketing sập |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm C2.7)** *"Vì sao nhóm tách dịch vụ? Nếu để chung thì hỏng chỗ nào?"* Nếu Booking và Marketing chung một DB thì trả voucher nằm cùng transaction. Tách ra thì phải có Saga và bù trừ.
2. Bù trừ khác rollback DB ở đâu? (Báo cáo 5.4: *"Bù trừ chạy sau khi bước trước đã commit, không phải lệnh database rollback"*.)
3. Vì sao bước bù trừ phải lũy đẳng? `rollbackBooking` có thể bị gọi từ **hai nguồn**: `BookingTimeoutScheduler` (30 giây/lần) và `PaymentFailedEvent`.
4. **Điểm yếu thật:** `MarketingGrpcClient.releasePromotion` bắt mọi `Exception` và chỉ `log.warn`. `rollbackBooking` và `cancelBooking` gọi Redis/gRPC/WebSocket **trước khi commit**: nếu commit thất bại, voucher đã trả nhưng đơn vẫn PAYMENT_PENDING. Cách sửa: `AfterCommit` (như `confirmBooking` đang làm) + lưu bước bù trừ như Phần B.
5. Choreography hay orchestration: CineMatrix đang dùng kiểu nào? (Phối hợp qua sự kiện, cộng thêm gọi gRPC trực tiếp; chưa có bộ điều phối lưu tiến độ.)
6. `pending` trong bài là danh sách trong RAM. Muốn bền vững thì lưu ở đâu? (Bảng trong DB, ghi cùng transaction với việc hủy đơn, tức lại là Outbox.)
