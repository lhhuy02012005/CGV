# Bản nháp bổ sung báo cáo — Giai đoạn 3

Tài liệu nguồn: Google Doc `BaoCao_QLDAPM` và file Excel `Nhom_20_XayDungHeThongDatVeXemPhimTrucTuyen.xlsx`. Bản nháp này **chưa được đưa vào Google Doc**. Các chỗ đánh dấu **[NHÓM CHỐT]** cần nhóm quyết định trước.

---

## A. Các điểm chưa thống nhất cần sửa

| # | Vị trí | Hiện trạng | Đề xuất |
| --- | --- | --- | --- |
| 1 | Doc, thân bài | Mục lục có 7 chương (IV Quản lý chất lượng, V Nhân sự, VI Rủi ro, VII Kết thúc), nhưng thân bài **không có chương Quản lý chất lượng**: chương IV là Nhân sự (trống), V Rủi ro, VI Kết thúc. Chương Kết thúc lại dẫn "tiêu chí tại Chương IV". | Chèn **Chương IV: Quản lý chất lượng** (mục C) trước Nhân sự, đánh số lại V–VII, rồi cập nhật mục lục. |
| 2 | Doc 2.5 + Chương III / Excel `XacDinhDuAn` D10 | Doc: 110.000.000đ (có bảng chi tiết). Excel: 2–3 triệu đồng cho bản demo. | **[NHÓM CHỐT]** Đề xuất giữ cả hai nhưng nói rõ: *ngân sách dự án 110 triệu đồng* (quy đổi ngày công và thiết bị theo giá thị trường, Chương III) và *chi phí tiền mặt thực tế cho bản demo học kỳ 2–3 triệu đồng* (VPS, tên miền, dịch vụ email). Sửa ô Excel và mục 2.5 theo cùng câu chữ. |
| 3 | Doc Bảng 3.2.1 dòng 4, Excel D7 | "VNPay/MoMo" | Hệ thống chỉ tích hợp VNPay. **[NHÓM CHỐT]** Đề xuất đổi thành "VNPay" ở cả hai nơi. |
| 4 | Doc 2.4, phần Khách hàng | "Quản lý & Điều phối đơn hàng: … cập nhật và chuyển tiếp trạng thái đơn hàng" | Đây là quyền của quản trị, khách hàng không chuyển trạng thái đơn. Xóa khỏi phần Khách hàng; phần Admin đã có "Quản lý Đơn đặt vé & Giao dịch thanh toán". |
| 5 | Excel `DanhSachChucNang` 9.2 | "Tra cứu vé dành cho khách vãng lai" | Backend có API `POST /bookings/guest-lookup`, nhưng FE không có trang và hệ thống đã bắt buộc đăng nhập khi đặt vé, nên không còn vé của khách vãng lai để tra. **[NHÓM CHỐT]** Đề xuất xóa 9.2 (khách vãng lai vẫn xem phim, rạp, lịch chiếu). |
| 6 | Doc, Bảng phân chia công việc | Trống | Điền theo mục B. |
| 7 | Doc, Chương Kết thúc + Kết luận | Viết ở thì tương lai ("sẽ được bổ sung sau khi có dữ liệu", "Khi triển khai, nhóm sẽ đối chiếu…") | Thay bằng kết quả thực tế (mục E, F). |
| 8 | Excel `BaoCaoTienDo` | Chỉ ghi tới tuần 9 | Thêm tuần 10–13 (mục G). |
| 9 | Doc, Danh mục từ viết tắt | Thiếu các thuật ngữ dùng ở chương mới | Thêm: JWT (JSON Web Token), QR (Quick Response code), CDC (Change Data Capture), VU (Virtual User, trong k6), PR (Pull Request). |

---

## B. Bảng phân chia công việc

Nhiệm vụ lấy từ Bảng 3.1.2 (Chương III). **[NHÓM CHỐT]** cột Đóng góp (%) do nhóm tự đánh giá; tổng phải bằng 100%.

| Thành viên | Nhiệm vụ chính | Đóng góp |
| --- | --- | --- |
| Vũ Hồng Vĩnh Khang | Trưởng nhóm, quản lý dự án; phân tích yêu cầu, xác định phạm vi, lập kế hoạch; thiết kế CSDL và kiến trúc; thi công chức năng xem/tìm kiếm phim, rạp, quản lý phim, rạp, phòng chiếu, ghế và lịch chiếu; kiểm thử luồng nghiệp vụ, hiệu năng; hoàn thiện tài liệu và nghiệm thu | …% |
| Nguyễn Văn Khanh | Cấu hình CSDL và môi trường; thi công chọn ghế, đặt vé, thanh toán, khuyến mãi và phân quyền; kiểm thử API; khắc phục lỗi; triển khai hệ thống | …% |
| Huỳnh Chí Văn | Chuẩn bị Backend project; thi công đăng ký, đăng nhập, quản lý tài khoản; soát vé, thống kê, báo cáo; tích hợp Frontend với Backend; khắc phục lỗi; kiểm tra sau triển khai | …% |
| Hoàng Phong Vũ | Chuẩn bị môi trường Frontend; thi công giao diện Frontend người dùng và quản trị; tích hợp Frontend với Backend | …% |
| Lê Khang Huy | Thiết kế giao diện và luồng tương tác (UI/UX); thi công giao diện Frontend | …% |

---

## C. CHƯƠNG IV: QUẢN LÝ CHẤT LƯỢNG

### 1. Lập kế hoạch chất lượng

Chất lượng của hệ thống được đánh giá trên hai mặt: hệ thống làm đúng các chức năng trong danh sách chức năng, và các nghiệp vụ liên quan đến tiền, ghế và vé luôn nhất quán khi có nhiều người dùng cùng lúc. Nhóm ưu tiên các tiêu chí gắn với rủi ro R1–R3 vì sai sót ở đó ảnh hưởng trực tiếp đến tiền và vé của khách.

| Mã | Tiêu chí | Cách đo | Ngưỡng đạt |
| --- | --- | --- | --- |
| CL1 | Đầy đủ chức năng | Đối chiếu từng chức năng cấp 2–3 trong danh sách chức năng với giao diện và API | Mọi chức năng trong phạm vi đều thao tác được trên giao diện |
| CL2 | Không đặt trùng ghế (R2) | Kiểm thử tải: nhiều tài khoản khác nhau cùng giữ một ghế | Đúng 1 yêu cầu thành công, các yêu cầu còn lại bị từ chối; chủ ghế ghi nhận đúng người thắng |
| CL3 | Thanh toán khớp đơn (R1) | Kiểm thử callback hợp lệ, lặp lại, sai chữ ký, sai số tiền; đối soát với cổng thanh toán | Chỉ xác nhận đơn khi chữ ký, mã đơn và số tiền đều đúng; callback lặp không tạo vé thứ hai |
| CL4 | Vé chỉ soát một lần (R3) | Soát cùng một vé hai lần bằng QR và nhập mã | Lần hai bị từ chối, hiển thị thời điểm và người đã soát |
| CL5 | Phân quyền | Gọi API quản trị bằng tài khoản không đủ vai trò | Bị từ chối (401/403) |
| CL6 | Hiển thị trên điện thoại (R6) | Kiểm tra các màn hình đặt vé ở chiều rộng 375 px | Không tràn ngang; thao tác được toàn bộ luồng đặt vé |
| CL7 | Hiệu năng giữ ghế | k6, 1.000 tài khoản đồng thời | Không có lỗi bất thường (timeout, 5xx); kết quả đúng như CL2 |
| CL8 | Kiểm thử tự động | Chạy bộ test của từng dịch vụ | Toàn bộ test nghiệp vụ đạt trước khi bàn giao |

### 2. Kế hoạch giám sát chất lượng

- **Quản lý mã nguồn.** Mỗi chức năng được làm trên một nhánh riêng và đưa vào nhánh chính qua Pull Request trên GitHub. Ít nhất một thành viên khác xem lại trước khi hợp nhất.
- **Các cấp kiểm thử.**
  - Kiểm thử đơn vị cho logic nghiệp vụ (tính giá, khuyến mãi, trạng thái thanh toán, hoàn tiền, đối soát).
  - Kiểm thử tích hợp với Redis thật cho giữ ghế, với CSDL H2 cho đặt vé và callback thanh toán.
  - Kiểm thử API qua Gateway với token đăng nhập thật.
  - Kiểm thử luồng nghiệp vụ trên giao diện: đặt vé, thanh toán, nhận vé, soát vé, hoàn vé.
  - Kiểm thử hiệu năng bằng k6.
- **Theo dõi lỗi.** Lỗi được phân ba mức:
  - *nghiêm trọng*: sai tiền, sai vé, sai ghế, lộ quyền;
  - *trung bình*: chức năng không dùng được nhưng không sai dữ liệu;
  - *nhẹ*: trình bày, câu chữ.

  Lỗi nghiêm trọng phải sửa và kiểm thử lại trước mốc tiếp theo.
- **Họp tiến độ hằng tuần.** Nhóm rà các chỉ số trong báo cáo tiến độ: số chức năng hoàn thành, số lỗi mở theo mức, kết quả bộ test.

### 3. Kế hoạch đảm bảo chất lượng sản phẩm bàn giao

Sản phẩm bàn giao gồm:
- mã nguồn ba kho (Backend, Frontend người dùng, Frontend quản trị);
- cấu hình Docker và hướng dẫn chạy;
- kết quả kiểm thử;
- tài liệu báo cáo.

Trước khi bàn giao, nhóm làm các bước sau:
1. Chạy lại toàn bộ bộ test trên đúng phiên bản sẽ bàn giao.
2. Chạy lại các luồng nghiệp vụ chính theo tiêu chí CL1–CL7.
3. Ghi lại kết quả kèm phiên bản và môi trường.

Sản phẩm chỉ được đề xuất nghiệm thu khi:
- CL2, CL3, CL4 đạt;
- không còn lỗi nghiêm trọng đang mở.

Các lỗi trung bình và nhẹ còn lại được liệt kê trong biên bản bàn giao kèm hướng xử lý.

---

## D. CHƯƠNG V: QUẢN LÝ NHÂN SỰ

### 1. Kế hoạch huy động nguồn nhân lực

Dự án do năm thành viên thực hiện trong tám tuần. Vai trò được phân theo chuyên môn ở Bảng 3.1.1:
- một quản lý dự án kiêm fullstack;
- hai lập trình viên backend;
- một lập trình viên frontend;
- một thiết kế UI/UX.

Mỗi đầu việc trọng yếu (đặt vé, thanh toán, tích hợp) có một người phụ trách chính và một người hỗ trợ, để giảm rủi ro R5. Nhân lực tập trung nhiều nhất ở giai đoạn phát triển (90 ngày công) và kiểm thử (34 ngày công), theo Bảng 3.1.2.

### 2. Kế hoạch đánh giá hiệu suất

Hiệu suất từng thành viên được đánh giá hằng tuần theo:
- công việc hoàn thành đúng hạn so với kế hoạch Gantt;
- chất lượng phần việc: số lỗi phát sinh và số lần phải sửa sau xem lại;
- mức độ phối hợp: tham gia họp, xem lại Pull Request, hỗ trợ thành viên khác.

Trưởng nhóm tổng hợp các chỉ số này vào báo cáo tiến độ. Cuối dự án, các chỉ số là căn cứ cho cột Đóng góp trong Bảng phân chia công việc.

### 3. Kế hoạch động viên và phát triển

- Giao việc theo thế mạnh, đồng thời cho mỗi thành viên ít nhất một đầu việc mới để học công nghệ: Kafka, Keycloak, Redis, Docker.
- Tổ chức các buổi chia sẻ ngắn khi một thành viên hoàn thành phần việc phức tạp (giữ ghế bằng Redis, tích hợp VNPay, CDC), để cả nhóm hiểu và hỗ trợ được nhau.
- Ghi nhận đóng góp công khai trong họp tuần. Điều chỉnh khối lượng việc khi thành viên gặp khó khăn hoặc trùng lịch thi.

### 4. Quy trình giải quyết xung đột

1. Hai bên trình bày quan điểm kèm căn cứ (yêu cầu, số liệu, ảnh hưởng đến tiến độ).
2. Nếu là bất đồng kỹ thuật, nhóm ưu tiên phương án đáp ứng tiêu chí chất lượng ở Chương IV và có thể kiểm chứng bằng kiểm thử.
3. Nếu chưa thống nhất, trưởng nhóm quyết định dựa trên phạm vi, tiến độ và rủi ro, rồi ghi lại quyết định.
4. Bất đồng về khối lượng hoặc chất lượng công việc được xử lý riêng, dựa trên các chỉ số đánh giá ở mục 2. Không xử lý trong buổi họp chung.

---

## E. Bổ sung Chương VII (Kết thúc dự án): kết quả kiểm thử

Đề xuất thêm mục **"3. Kết quả kiểm thử trước bàn giao"** giữa "Quy trình bàn giao và nghiệm thu" và "Bài học kinh nghiệm". Ảnh chụp nên lấy cùng lần chạy với số liệu.

Kiểm thử được thực hiện ngày 05/12/2026 trên môi trường Docker local, gồm toàn bộ dịch vụ, Kafka, Redis, PostgreSQL và Keycloak.

| Tiêu chí | Kết quả | Minh chứng (ảnh cần chụp) |
| --- | --- | --- |
| CL2 Không đặt trùng ghế | **Đạt.** k6 với 1.000 tài khoản khác nhau cùng giữ một ghế: 1 thành công, 999 bị từ chối, 0 lỗi bất thường; chủ ghế trong Redis trùng tài khoản thắng. Kiểm thử tích hợp: 50 yêu cầu cùng ghế → 1 thành công, 49 xung đột | Console k6 (RUN_ID `20261204T181939Z-f17ccee9`) |
| CL7 Hiệu năng giữ ghế | **Đạt ngưỡng đúng/sai, độ trễ cao.** 105,5 yêu cầu/giây; trung vị 4,99 s, p95 8,45 s, p99 8,76 s. Toàn hệ thống và công cụ đo chạy trên cùng một máy (Docker 6 CPU), 1.000 yêu cầu đồng thời qua Gateway; một lần giữ ghế đơn lẻ mất 11,7 ms (trung bình). | Bảng số liệu k6 |
| CL3 Thanh toán khớp đơn | **Đạt.** Thanh toán thật trên VNPay sandbox (thẻ test NCB, mã GD VNPay 15759903) → giao dịch thành công, đơn tự chuyển "Đã xác nhận" sau ≈0,9 s qua CDC; trang kết quả gọi lại lần hai không tạo vé trùng; callback sai chữ ký, sai số tiền, lặp lại đều được xử lý đúng (bộ test PaymentService 30/30). Phát hiện và sửa một lỗi: hệ thống từ chối callback thật vì đòi tham số tiền tệ mà VNPay không gửi. | Màn hình "Vé đã xác nhận", log đối soát |
| CL4 Vé chỉ soát một lần | **Đạt.** Lần soát thứ hai bị chặn, hiển thị thời điểm và người đã soát | Màn hình soát vé |
| CL5 Phân quyền | **Đạt** (bộ test WebMvc phân quyền ở các dịch vụ) | — |
| CL6 Điện thoại | **Đạt sau khi sửa.** Trang chi tiết phim từng tràn ngang ở 375 px làm mất nút menu; đã sửa. Các màn hình còn lại đạt | Ảnh 375 px trang chủ, chọn ghế, vé |
| CL1 Đầy đủ chức năng | Lưu form voucher, loại ghế, hồ sơ, đổi mật khẩu đều lưu đúng; hoàn/hủy vé, từ chối yêu cầu hủy vé, đối soát chạy đúng | Ảnh các màn hình |
| CL8 Kiểm thử tự động | Các test nghiệp vụ đạt: commondto 1/1, identity 15/15, catalog 6/6, booking 51 đạt + 1 bỏ qua (gồm 7 test Redis chạy trong container Linux), payment 30/30, marketing 11/11, notification 1/1, media 3/3. Năm test khởi động toàn ứng dụng (`contextLoads`) lỗi do máy thử có PostgreSQL khác chiếm cổng 5432, không phải lỗi mã. | Báo cáo surefire |

**Chưa kiểm thử được (ghi vào danh sách vấn đề còn mở):**
- đối soát và hoàn tiền thật: API truy vấn/hoàn tiền của VNPay sandbox trả lỗi 99 cho mọi yêu cầu của merchant nhóm (kể cả yêu cầu cố tình sai), nhiều khả năng merchant chưa được mở API này; hệ thống xử lý đúng nhánh lỗi (ghi log, không đổi trạng thái đơn) — đúng rủi ro R4;
- gửi email vé có mã QR, vì chưa cấu hình khóa dịch vụ email;
- quét QR bằng camera.

**Lỗi nhẹ còn mở:**
- vé phòng IMAX in định dạng "2D Digital";
- banner phim sắp chiếu vẫn có nút "Đặt vé ngay";
- yêu cầu hủy vé dùng hộp thoại mặc định của trình duyệt.

---

## F. Viết lại "Bài học kinh nghiệm" và "Kết luận"

**Bài học kinh nghiệm** (thay đoạn cuối "sẽ được bổ sung sau…"):

Quá trình kiểm thử cho thấy giả định về đối tác bên ngoài phải được kiểm chứng bằng tài liệu chính thức và dữ liệu thật, không chỉ bằng dữ liệu tự tạo. Bộ test thanh toán ban đầu đạt hoàn toàn nhưng vẫn bỏ sót việc VNPay không gửi tham số tiền tệ về hệ thống. Nhóm cũng nhận thấy các trường hợp "không có phản hồi", như khách đóng trang thanh toán giữa chừng, cần được thiết kế từ đầu: nếu không, ghế có thể bị giữ mãi. Nhóm đã bổ sung cơ chế tự đối soát với cổng thanh toán cho trường hợp này. Cuối cùng, môi trường kiểm thử cần được chuẩn hóa sớm: một số lỗi chỉ xuất hiện trên máy Windows của thành viên (trùng cổng CSDL, công cụ chỉ chạy trên Linux), làm mất thời gian ở tuần kiểm thử. Rủi ro R4 (chậm có môi trường thanh toán thử nghiệm) đã xảy ra đúng như dự báo, và biện pháp giảm thiểu bằng phản hồi mô phỏng đã giúp nhóm không bị dừng việc.

**Kết luận** (thay đoạn thứ hai):

Hệ thống đã hoàn thành các chức năng chính trong phạm vi: tra cứu phim, rạp, lịch chiếu; chọn ghế theo thời gian thực; thanh toán VNPay; vé điện tử QR; soát vé; hoàn/hủy vé; đối soát giao dịch và thống kê. Kiểm thử trước bàn giao xác nhận các tiêu chí trọng tâm về tính nhất quán đều đạt:
- không đặt trùng ghế khi 1.000 người cùng tranh một ghế;
- đơn chỉ được xác nhận khi giao dịch hợp lệ;
- vé không soát được hai lần.

Các hạng mục còn mở (đối soát và hoàn tiền thật trên VNPay sandbox, email vé) phụ thuộc thông tin tích hợp từ nhà cung cấp và được ghi trong biên bản bàn giao.

---

## G. Excel — sheet BaoCaoTienDo: bổ sung tuần 10–13

**[NHÓM CHỐT]** Nội dung dưới đây dựa trên lịch sử commit và kết quả kiểm thử; nhóm chỉnh lại theo thực tế từng tuần. Đổi ô "Tuần: 1 đến 9" thành "1 đến 13".

| STT | Nội dung công việc đã hoàn thành | Chi tiết |
| --- | --- | --- |
| 9 | Hoàn thiện chức năng còn thiếu theo danh sách chức năng | Nhật ký soát vé, yêu cầu hủy vé của khách, phân quyền loại ghế, lọc rạp theo tiện ích |
| 10 | Vá phân quyền | Bắt buộc vai trò nhân viên với API quản trị và API ghi danh mục |
| 11 | Loại bỏ dữ liệu giả ở giao diện | FE quản trị hiển thị lỗi thật thay cho dữ liệu mẫu; bỏ điểm đánh giá giả ở FE người dùng |
| 12 | Kiểm thử toàn luồng | Đặt vé → thanh toán → xác nhận qua CDC → soát vé; đối soát, hoàn/hủy vé; giao diện điện thoại; lưu form |
| 13 | Kiểm thử hiệu năng | k6 1.000 tài khoản tranh một ghế: 1 thành công / 999 từ chối |
| 14 | Sửa lỗi phát hiện khi kiểm thử | Callback VNPay thật bị từ chối; giao dịch treo giữ ghế; tràn ngang trên điện thoại; đặt vé nhanh hiện suất đã qua |
| 15 | Hoàn thiện báo cáo | Chương Quản lý chất lượng, Nhân sự, kết quả kiểm thử |

Khó khăn và hướng xử lý (thay câu "không gặp khó khăn…"): Thanh toán thật trên VNPay sandbox đã chạy thông; riêng API đối soát/hoàn tiền của VNPay sandbox trả lỗi 99 cho merchant của nhóm (rủi ro R4), nhóm liên hệ VNPay **[NHÓM CHỐT: cập nhật khi có phản hồi]** và đã kiểm thử nhánh lỗi trong lúc chờ.
