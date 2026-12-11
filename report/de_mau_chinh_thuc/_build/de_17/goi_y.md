# Gợi ý chấm và vấn đáp – Đề số 17 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_17.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A – TODO 1, 2 | Tầng 1 lõi: tầng service ghép dữ liệu từ nhiều nguồn | `SeatLockServiceImpl.getBookedSeatIds/getActiveLockedSeatIds`, `SeatLockController` (2 endpoint tách rời), báo cáo 4.4 (*"trạng thái booking và SeatClaim … quyết định"*) |
| A – TODO 3 | Tầng 1 chọn thêm: exception handler toàn cục | `ErrorCode` (CommonDTO) |
| B | Tầng 3 – C2.3 Realtime phía máy chủ (WebSocket, quản lý kết nối, gửi đúng thời điểm) | `WebSocketConfig` (`/ws/seats`, `/topic`), `AfterCommit.java`, `confirmBooking` (dùng AfterCommit), `cancelBooking`/`rollbackBooking` (chưa dùng), báo cáo 4.4 + 5.4 |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-1 | Xét khóa Redis trước ghế đã đặt | B2 thành `HELD` thay vì `BOOKED` (khóa còn sót đè lên dữ liệu DB) |
| A-1 | Xét khóa trước bảo trì | B1 thành `HELD_BY_ME` |
| A-1 | Sắp theo chuỗi | `A1, A10, A2` |
| A-3 | `lockOwner.equals(userId)` khi userId null | Vẫn đúng (`equals(null)` = false), nhưng nếu viết `userId.equals(lockOwner)` thì NPE → 500 |
| B-1 | Gửi thẳng `convertAndSend` (giống `cancelBooking` hiện tại) | Dòng "trước commit" đã có tin; dòng 2 clientA nhận RELEASE [A2] dù DB rollback |
| B-4 | Không bọc try/catch | Ngoại lệ từ broker lan ra sau commit; client nhận 500 dù đơn **đã** hủy |
| B-3 | Gọi `registerSynchronization` khi không có transaction | `IllegalStateException: no tx` |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm C2.3)** *"Chạy 2 bản server thì hai người ở hai bản có nhận được tin của nhau không?"* **Không**: `enableSimpleBroker` là broker **trong bộ nhớ** của từng instance. Muốn nhiều instance thì dùng broker relay (RabbitMQ STOMP) hoặc Redis pub/sub.
2. Vì sao WebSocket cho sơ đồ ghế mà **SSE** cho trạng thái đơn? (Báo cáo 4.4: SSE một chiều cho `PAYMENT_CONFIRMED/FAILED`.)
3. Báo cáo viết *"Một khóa tự hết hạn không tự phát thông điệp RELEASE; client cần tải lại sơ đồ ghế"*. Vì sao? Redis TTL hết hạn thì không có code Java nào chạy. Có cách nào phát? (Redis keyspace notifications, nhưng không bảo đảm giao tin.) Đây là lý do cần API sơ đồ ghế ở Phần A.
4. Thông báo realtime **không phải** lớp phân xử tranh chấp (báo cáo 4.4). Vì sao FE không được tin tin nhắn WebSocket để quyết định đặt vé?
5. **Điểm yếu thật:** `cancelBooking` và `rollbackBooking` phát RELEASE, nhả khóa Redis, gọi gRPC **trước commit**; chỉ `confirmBooking` dùng `afterCommit`. Sửa thế nào? (Bọc các bước đó trong `afterCommit.run(...)`, đúng như Phần B.)
6. Kênh WebSocket `/ws/seats` có xác thực không? Ai cũng subscribe được `/topic/showtimes.*`. Tin có chứa `userId` của người giữ ghế (`SeatRealtimeEvent.userId`), vậy có lộ thông tin không?
7. `getActiveLockedSeatIds` dùng `redisTemplate.keys(pattern)`. Lệnh `KEYS` O(N) chặn Redis khi dữ liệu lớn; nên dùng `SCAN` hoặc một Set/Hash theo suất chiếu.
