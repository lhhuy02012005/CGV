# CineMatrix - Backend đặt vé xem phim mô phỏng

Spring Boot **4.1.1**, **JDK 17**, Maven multi-module. Repository gồm 7 service (Identity, Catalog, Booking, Payment, Marketing, Media, Notification) và thư viện `commondto`. Package `com.cgv` là định danh mã nguồn cũ; tên sản phẩm trong nghiên cứu là CineMatrix.

Hướng dẫn IntelliJ/Maven, test Booking/Payment trên H2, Redis và PostgreSQL thật, cùng k6 có JWT: [`docs/TESTING_BOOKING_PAYMENT.md`](docs/TESTING_BOOKING_PAYMENT.md). Chỉ ghi kết quả thực đo của mỗi RUN_ID; không coi k6 giữ ghế là test thanh toán VNPay.

### Upload poster Cloudinary

MediaService cấp chữ ký qua `GET /api/v1/media/cloudinary/upload-signature` (JWT có `CONTENT_MANAGER`, `SUPER_ADMIN` hoặc `movie:manage`). FE quản trị gửi ảnh trực tiếp tới Cloudinary rồi lưu `secure_url` trong phim. API secret chỉ đặt ở BE; S3 presigned URL cũ (`GET /api/v1/media/presigned-url`) vẫn giữ, yêu cầu cùng quyền như trên.

Đặt `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` trong `.env` (không commit); Docker Compose tự đọc `.env` khi chạy từ thư mục BE. Build JAR MediaService trước, rồi chạy `docker compose -f docker-compose-dev.yml up -d --build --no-deps media-service`. Nếu chạy IntelliJ, đặt ba biến trong Run Configuration của MediaService. Thiếu biến, endpoint ký trả 503; Cloudinary phải cho phép signed upload, tài khoản cần đủ quota. Giá trị cloud name xem tại Cloudinary Console. Không đưa API secret vào `VITE_*`, Git hoặc báo cáo. Các môi trường Kubernetes cần cấp ba biến tương ứng qua Secret/ConfigMap trước khi deploy. S3 mặc định tắt; nếu cần dùng endpoint S3 cũ, đặt `AWS_S3_ENABLED=true` cùng bucket và thông tin xác thực AWS hợp lệ.

## Chạy toàn bộ hệ thống (Backend + 2 Frontend)

Mục 1–10 bên dưới mô tả **lát cắt demo giữ ghế** do `scripts/demo.py` điều khiển (chỉ bật một phần stack). Để chạy đủ 7 dịch vụ cùng FE người dùng (`CGV-FE-USER`, cổng 5173) và FE quản trị (`CGV-FE-ADMIN`, cổng 5174):

```bash
# 1. Cấu hình local (.env.demo) và build toàn bộ JAR
python3 scripts/demo.py init
mvn -B -DskipTests package

# 2. Khởi động toàn bộ stack (PostgreSQL, Redis, 3 Kafka, Keycloak, Kong, Elasticsearch, 7 service)
docker compose --env-file .env.demo -f docker-compose-dev.yml up -d --build
docker compose --env-file .env.demo -f docker-compose-dev.yml ps
```

Đợi 1–3 phút cho các service khởi động xong (Flyway chạy migration lúc này). Sau đó bật Outbox/CDC — **bắt buộc** nếu muốn thanh toán xong thì đơn tự chuyển `CONFIRMED` và gửi email vé:

```bash
docker exec -i -e KAFKA_BOOTSTRAP_SERVERS=cgv-kafka-1:19092 cgv-kafka-1 sh < scripts/init-kafka-topics.sh
docker exec -i -e CDC_DB_PASSWORD=cdc-local-only cgv-postgres psql -U postgres -d cgv < debezium/prepare-local-role.sql
docker exec -i cgv-postgres psql -U postgres -d cgv < debezium/publications.sql
python3 scripts/register-outbox-cdc.py --local
python3 scripts/register-outbox-cdc.py --status   # cả 2 connector phải RUNNING
```

Trên **Windows PowerShell** không có toán tử `<`; dùng `Get-Content` thay thế:

```powershell
Get-Content scripts/init-kafka-topics.sh -Raw | docker exec -i -e KAFKA_BOOTSTRAP_SERVERS=cgv-kafka-1:19092 cgv-kafka-1 sh
Get-Content debezium/prepare-local-role.sql -Raw | docker exec -i -e CDC_DB_PASSWORD=cdc-local-only cgv-postgres psql -U postgres -d cgv
Get-Content debezium/publications.sql -Raw | docker exec -i cgv-postgres psql -U postgres -d cgv
```

Frontend (mỗi repo một terminal):

```bash
# CGV-FE-USER → http://localhost:5173
cp .env.example .env.development
npm install && npm run dev

# CGV-FE-ADMIN → http://localhost:5174
# .env của repo đang trỏ gateway AWS; tạo .env.development.local (đã có trong .gitignore) để dùng local
echo "VITE_API_GATEWAY_URL=http://localhost:8000" > .env.development.local
npm install && npm run dev
```

Tài khoản thử nghiệm (mật khẩu `12345678`, chi tiết tại `danh_sach_tai_khoan_test.md`):

| Vai trò | Tài khoản | Dùng ở |
| --- | --- | --- |
| Quản trị tối cao | `superadmin.headquarters.enterprise@cgv.vn` | FE admin |
| Quản lý cụm rạp | `cinemamanager.vincom.dongkhoi@cgv.vn` | FE admin |
| Nhân viên soát vé | `ticketstaff.boxoffice.crescentmall@cgv.vn` | FE admin (đơn vé, soát vé) |
| Quản lý nội dung | `marketing.contentlead.digital@cgv.vn` | FE admin (phim, voucher) |
| Khách hàng | `lhhuy.2005@gmail.com` | FE user |

Keycloak chỉ import `keycloak/cgv-realm-export.json` khi realm **chưa tồn tại**. Nếu volume PostgreSQL đã có realm từ bản export cũ, các tài khoản nhân viên ở trên có thể không có (đăng nhập báo sai mật khẩu). Nạp bổ sung mà không xóa volume: Keycloak Admin Console `http://localhost:8180` → realm `cgv-realm` → **Realm settings → Action → Partial import** → chọn `keycloak/cgv-realm-export.json`, tick **Users**, chọn **Skip** cho tài khoản đã tồn tại.

## Phân quyền API

Quyền lấy từ `realm_access.roles` của JWT (gồm cả quyền con của role tổng hợp). Role `MEMBER_USER` của khách hàng có sẵn `ticket:view` và `ticket:book`, vì vậy **không dùng hai quyền này để mở API quản trị**.

| Nhóm API | Quyền cần có |
| --- | --- |
| Đặt vé, giữ/nhả ghế, xem/hủy đơn của mình, yêu cầu hủy vé | Đăng nhập; BE kiểm tra chủ sở hữu bằng `sub` của JWT |
| Tìm đơn, soát vé (`/bookings/admin/search`, `/admin/check-in`) | `TICKET_STAFF`, `CINEMA_MANAGER`, `SUPER_ADMIN` |
| Thống kê (`/bookings/admin/statistics`) | `report:view`, `TICKET_STAFF`, `CINEMA_MANAGER`, `SUPER_ADMIN` |
| Hoàn vé, từ chối yêu cầu hủy | `ticket:refund`, `CINEMA_MANAGER`, `SUPER_ADMIN` |
| Rạp, phòng, ghế, loại ghế, tiện ích, khu vực, lịch chiếu | `cinema:manage` / `showtime:manage`, `CINEMA_MANAGER`, `SUPER_ADMIN` |
| Phim, thể loại, diễn viên, upload ảnh | `movie:manage`, `CONTENT_MANAGER`, `SUPER_ADMIN` |
| Bài viết, sự kiện | `content:manage`, `CONTENT_MANAGER`, `SUPER_ADMIN` |
| Voucher (tạo/sửa/xóa) | `promotion:manage`, `SUPER_ADMIN` |
| Giao dịch, đối soát, hoàn tiền (`/payments/admin/**`) | `payment:view` / `ticket:refund`, `CINEMA_MANAGER`, `SUPER_ADMIN` |
| Trạng thái thanh toán của một đơn (`/payments/booking/{id}`) | Chủ đơn hoặc nhân sự ở trên; người khác nhận 404 |
| Người dùng, vai trò, hạng thành viên (ghi) | `SUPER_ADMIN` |

API đọc danh mục (phim, rạp, lịch chiếu, ghế, loại ghế, khu vực, thể loại) công khai.

## Thanh toán VNPay: đối soát, hoàn tiền và yêu cầu hủy vé

- **Đối soát:** `POST /api/v1/payments/admin/{paymentId}/reconcile` gọi `querydr` của VNPay, so trạng thái và số tiền với bản ghi nội bộ, ghi kết quả vào log giao dịch; **không tự sửa trạng thái**. FE admin → Thanh toán có nút đối soát từng giao dịch và đối soát hàng loạt giao dịch đang chờ.
- **Hoàn tiền:** `POST /api/v1/payments/admin/refund/booking/{bookingId}` gọi `refund` của VNPay (hoàn toàn phần). Nút **Hoàn** ở FE admin hoàn tiền trước, thành công mới hủy vé và nhả ghế; VNPay từ chối thì vé giữ nguyên. Nếu không xác minh được chữ ký phản hồi, giao dịch chuyển `REFUND_PENDING` để không hoàn hai lần — cần đối soát thủ công.
- **Yêu cầu hủy vé của khách:** `POST /api/v1/bookings/{id}/refund-request` (vé `CONFIRMED`, trước giờ chiếu, kèm lý do). Admin duyệt bằng nút Hoàn (`APPROVED`) hoặc từ chối bằng `POST /api/v1/bookings/admin/refund-request/{id}/reject` (`REJECTED`, kèm lý do). Khách soát vé vào rạp thì yêu cầu đang chờ tự chuyển `REJECTED`.
- **Soát vé:** lưu `checked_in_at`/`checked_in_by`; quét lại vé đã dùng trả thông báo kèm giờ và người đã soát.
- **Triển khai Kubernetes:** Terminal ID (`VNPAY_TMNCODE`) và return URL nằm trong `k8s/01-configmap.yml`; Hash Secret đặt ở khoá `VNPAY_HASH_SECRET` của Secret `cgv-global-secrets` (tạo từ `k8s/02-secrets.example.yml`, không commit). Trong trang quản lý merchant VNPay, khai báo IPN URL là `https://<domain HTTPS của gateway>/api/v1/payments/vnpay-ipn`; IPN phải gọi được từ Internet qua HTTPS, nếu không thì đơn chỉ được cập nhật khi khách quay về trang kết quả. Keycloak lấy secret của client `CGV_App` từ khoá `CLIENT_SERECT` của cùng Secret, nên identity-service và realm luôn dùng chung một giá trị; realm chỉ được import khi DB Keycloak chưa có realm `cgv-realm`, realm đã tồn tại thì phải đổi secret trong Keycloak admin.
- Đối soát và hoàn tiền gọi trực tiếp VNPay sandbox nên cần mạng. Giao dịch seed (`VNPAY-TX-...`) không phải giao dịch VNPay thật nên đối soát sẽ báo lệch.

## Migration theo service

| Service | Phiên bản | Nội dung |
| --- | --- | --- |
| Catalog | V1–V3, V4 (`db/demo`, chỉ profile `dev`) | Schema, seed, lịch chiếu demo cuối năm 2026 |
| Catalog | V5 | Cột `movies.country` và quốc gia cho phim mẫu |
| Catalog | V6 | Sửa dữ liệu phim mẫu bị lệch (Conan/Dune/Godzilla), 33 diễn viên/đạo diễn mẫu, độ tuổi còn trống, giờ kết thúc suất chiếu theo thời lượng phim |
| Booking | V5 | `checked_in_at/by`, cột yêu cầu hủy vé (`refund_request_*`) |
| Identity | V5 | Ngày sinh, giới tính, địa chỉ trong hồ sơ |

Catalog cập nhật trạng thái chiếu của phim (`showing_status`) lúc 00:05 hằng ngày **và mỗi lần service khởi động**, rồi index lại toàn bộ phim lên Elasticsearch (gồm tên diễn viên, nên tìm được phim theo diễn viên).

## 1. Phạm vi chạy được trong gói bàn giao

Lát cắt demo: **giữ ghế → tranh chấp → kiểm tra chủ sở hữu → nhả ghế → chạy k6 1.000 request tranh cùng một ghế**.

Luồng dùng Kong, Booking, Catalog gRPC, PostgreSQL và Redis Lua. Bản hiện tại bắt JWT khi giữ/nhả ghế, tạo/xem/hủy đơn và tạo URL VNPay; `X-User-Id` không cấp quyền. Không còn phiên khách hoặc cờ bỏ qua đăng nhập. Kết quả k6 ngày 22/10/2026 đo JAR cũ với chủ mô phỏng; số liệu của bản hiện tại (RUN_ID `20261204T181939Z-f17ccee9`, 1.000 JWT khác chủ: 1 thành công/999 xung đột) và các kiểm thử toàn luồng khác ở [`docs/KIEM_THU_TOAN_LUONG.md`](docs/KIEM_THU_TOAN_LUONG.md).

FE không lưu phiên guest hay mã đơn trong `sessionStorage`. Khi quay từ VNPay, mã đơn nằm trong `vnp_TxnRef`; khi mở lại suất chiếu, FE gọi `GET /api/v1/bookings/my-pending?showtimeId=<UUID>` bằng JWT. API chỉ trả đơn `PAYMENT_PENDING` của chính chủ; lỗi tra cứu thì FE chặn đặt mới cho đến khi kiểm tra lại. Redis TTL chỉ dùng giữ ghế tạm, không là phiên đăng nhập.

## 2. Chuẩn bị trước khi chạy

| Thành phần | Cần chuẩn bị |
| --- | --- |
| Hệ điều hành | macOS, Linux, Windows (WSL2 hoặc PowerShell — với PowerShell dùng `Get-Content ... \| docker exec -i ...` thay cho `<`, xem mục "Chạy toàn bộ hệ thống"); dùng terminal trong thư mục BE. |
| Java | **JDK 17**; `java -version` và Java mà Maven sử dụng cần cùng phiên bản. |
| Maven | Maven 3.9 trở lên, lệnh `mvn` trong PATH. |
| Python | Python 3.10 trở lên, lệnh `python3`; script chỉ dùng thư viện chuẩn. |
| Docker | Docker Engine và Compose v2 trở lên. Với Docker Desktop, mở ứng dụng và chờ Engine sẵn sàng. |
| k6 | Script dùng k6 trong PATH nếu có; nếu chưa cài thì tự dùng image `grafana/k6:1.3.0`. |
| Kết nối mạng | Lần đầu cần tải Maven dependencies và Docker images. Các lần sau có thể dùng cache. |
| Tài nguyên | Điểm bắt đầu đề xuất cho stack local: cấp khoảng 4 CPU, 8 GiB RAM cho Docker và còn khoảng 15 GiB đĩa. Đây là cấu hình chuẩn bị, không phải mức tối thiểu đã benchmark. |
| Cổng máy | Dành cổng 5432, 6379, 8000, 8082, 8083, 8180, 9090, 9092, 9094, 9096, 9200 cho stack. Nếu đã chạy bản CineMatrix khác, kiểm tra tránh trùng cổng/container. |

Lát cắt giữ ghế không gọi nhà cung cấp email, thanh toán hoặc lưu trữ tệp. Các chức năng đó có cấu hình dịch vụ ngoài riêng. Frontend là tùy chọn cho lát cắt này; các lệnh HTTP/script đủ để thực hiện demo và đo k6.

Từ thư mục BE, kiểm tra môi trường:

```bash
python3 scripts/demo.py doctor
```

Nếu Docker báo không kết nối được daemon, mở Docker Desktop rồi chạy lại. Nếu Java sai phiên bản, chỉnh `JAVA_HOME`/`PATH` về JDK 17 trước khi build.

## 3. Tạo cấu hình local

```bash
python3 scripts/demo.py init
```

Lệnh tạo **`.env.demo`** từ `.env.demo.example`, dùng tài khoản PostgreSQL local trong Compose và lấy client secret của `CGV_App` từ realm JSON local để đồng bộ cấu hình. Lệnh giữ nguyên `.env` hiện có và không in secret. Nếu `.env.demo` đã tồn tại, nó được giữ lại.

Repo không còn chứa sẵn Hash Secret của VNPay hay key Brevo. Muốn thử thanh toán, điền `VNPAY_TMNCODE` và `VNPAY_SECRECTKEY` (Terminal ID và Hash Secret trong email VNPay sandbox gửi khi đăng ký merchant test) vào `.env.demo`; thiếu secret thì PaymentService ghi lỗi lúc khởi động và từ chối tạo giao dịch. Muốn gửi email OTP/vé, điền `BREVO_API_KEY` và `EMAIL` (sender đã xác minh trong Brevo); `BREVO_TEMPLATE_ID=0` dùng nội dung email có sẵn, không cần tạo template.

Các lệnh `demo.py` gọi Compose với `--env-file .env.demo`. Tệp này dành cho demo local, không đưa vào gói bàn giao. Không cần chép thông tin tài khoản dịch vụ ngoài vào để chạy giữ ghế.

## 4. Build và khởi động

```bash
python3 scripts/demo.py start
```

Script thực hiện tuần tự:

1. Kiểm tra Java, Maven, Docker và Compose.
2. Chạy `mvn -B -DskipTests package` tại POM gốc; build `commondto` và các service theo reactor. Lệnh này build ứng dụng, không phải kết quả kiểm thử.
3. Build image và khởi động PostgreSQL, Redis, 3 Kafka broker, Keycloak, Elasticsearch, CatalogService, BookingService và Kong.
4. Chờ tối đa 300 giây: Redis phản hồi PONG, các bảng cần thiết đã có, Gateway gọi được API đọc ghế đã đặt.
5. In `READY` khi đường đi của lát cắt sẵn sàng. Container trạng thái `Up` riêng lẻ chưa đủ để kết luận ứng dụng đã sẵn sàng.

Nếu chỉ cần kiểm tra sau khi hệ thống đã chạy:

```bash
python3 scripts/demo.py wait
python3 scripts/demo.py status
```

Các địa chỉ local:

| Địa chỉ | Công dụng |
| --- | --- |
| `http://localhost:8000/api/v1/bookings/seat-locks` | POST giữ ghế, DELETE nhả ghế qua Kong. |
| `http://localhost:8082/api/v1/actuator/health` | Health của BookingService. |
| `http://localhost:8082/api/v1/swagger-ui.html` | Tài liệu API của BookingService. |
| `http://localhost:8180` | Keycloak local. |
| `http://localhost:9200` | Elasticsearch local của Catalog. |

## 5. Migration và dữ liệu demo

Flyway chạy khi ứng dụng khởi động. Identity/Catalog/Booking/Payment/Marketing có bảng lịch sử riêng; trong lát cắt, Catalog và Booking áp dụng migration của chúng. Hibernate dùng **`ddl-auto: validate`**: kiểm tra schema, không tự tạo/sửa bảng.

### Phim, poster và lịch cuối năm 2026

Catalog migration `catalogservice/src/main/resources/db/demo/V4__year_end_2026_demo_catalog.sql` chỉ được profile `dev` nạp; profile `prod` không đọc thư mục `db/demo`. Không dùng chung database đã chạy `dev` với `prod` vì lịch sử Flyway của DB demo có V4. V4 sửa poster hỏng của ba phim cũ, bổ sung ba phim và nạp lịch từ **04/11 đến 31/12/2026** tại sáu phòng demo. Phim/poster là nội dung phim thực; **ngày/giờ chiếu, rạp, giá vé là dữ liệu giả lập cho bài tập, không phải lịch CGV công bố**. Phim cũ là suất chiếu lại giả lập; phim mới chỉ được xếp lịch từ ngày phát hành. Ảnh lấy từ TMDb/Rotten Tomatoes qua URL ngoài, cần mạng và có thể thay đổi hoặc bị chặn hotlink; chỉ dùng cho demo, kiểm tra quyền sử dụng trước khi phát hành công khai. Ngày phát hành dùng theo thị trường Bắc Mỹ, không khẳng định là ngày khởi chiếu tại Việt Nam.

Clone mới: chạy `python3 scripts/demo.py init`, rồi `python3 scripts/demo.py start` ở mục 3–4. `start` build Catalog JAR, build lại image và Flyway nạp V1–V4; **không cần import SQL tay, không xóa Docker volume**. Với stack Compose đã chạy nhưng chưa có V4:

```bash
JAVA_HOME=$(/usr/libexec/java_home -v 17) mvn -B -pl catalogservice -am -DskipTests package # macOS; Linux/WSL: đặt JAVA_HOME tới JDK 17
docker compose --env-file .env.demo -f docker-compose-dev.yml up -d --build --no-deps catalog-service
docker compose --env-file .env.demo -f docker-compose-dev.yml logs --tail=100 catalog-service
docker exec -i cgv-postgres psql -v ON_ERROR_STOP=1 -U postgres -d cgv < scripts/check-demo-catalog-2026.sql
```

Migration chỉ chạy một lần trên mỗi DB; restart không nạp trùng hoặc đặt lại vé đã bán. `showing_status` được Catalog tự đồng bộ theo ngày khởi chiếu/kết thúc lúc 00:05 hằng ngày và mỗi lần service khởi động (VD: Hunger Games chuyển `NOW_SHOWING` từ 20/11, Avengers từ 18/12). Sau thay đổi trực tiếp trong DB, cache Catalog (`movies:detail`, `movies:now-showing`, `movies:coming-soon`, `showtimes`/`cinemaSchedule`) có thể còn dữ liệu cũ đến hết TTL; không `FLUSHALL` Redis vì Redis còn giữ khóa ghế.

V1 tạo schema, V2 nạp seed, các phiên bản sau đồng bộ schema hiện tại. Với database đã ghi nhận V1/V2, restart hoặc build lại không chạy lại seed. Baseline 0 trong profile dev cho phép V1 vẫn được thực hiện khi schema dùng chung đã có bảng của dịch vụ khác; baseline không xác nhận bảng cũ đã đúng.

### Danh mục 40 phim để xem phân trang và tìm kiếm

Sau khi Catalog và Elasticsearch đã khởi động, chạy từ thư mục BE:

```bash
docker exec -i cgv-postgres psql -v ON_ERROR_STOP=1 -U postgres -d cgv < scripts/seed-search-movies.sql
python3 scripts/sync-movie-search.py
curl -s 'http://localhost:8000/api/v1/catalogs/movies?page=4&size=12'
curl -s 'http://localhost:8000/api/v1/catalogs/movies/search?keyword=Incepton&size=50'
```

SQL nạp 40 phim có thật với UUID cố định; ngày phát hành tham khảo Wikidata (ưu tiên Hoa Kỳ), poster tham chiếu Wikipedia/TMDb. Không phải ngày chiếu tại CGV; phim lưu `ENDED`, không có suất chiếu hay vé. `end_date` để trống, tác vụ đồng bộ không tự đưa phim lưu trữ trở lại `NOW_SHOWING`. Script chỉ cập nhật bản ghi cũ còn synopsis demo; không ghi đè phim sửa tay. Ảnh hotlink thuộc quyền tác giả/nguồn ngoài, có thể mất hoặc bị giới hạn tải; không tuyên bố poster CGV chính thức. Vì ghi SQL không phát sự kiện Spring, script thứ hai nạp lại phim từ PostgreSQL sang index `movies` có analyzer hiện hữu; không xóa Redis hoặc dữ liệu vé. Trên DB local ngày 06/11/2026: 9 phim cũ + 40 phim tham khảo = 49 phim/49 tài liệu index; API cỡ 12 trả 5 trang. FE hiển thị phân trang ở danh mục, ô tìm kiếm gọi API Elasticsearch. Bộ 49 phim chỉ chứng minh chức năng; không đủ để kết luận Elasticsearch nhanh hơn SQL. Kết quả lệ thuộc dữ liệu local và số bản ghi khác khi chạy trên máy mới.

Admin quản lý tài khoản qua Identity/Keycloak: tạo, sửa, thay vai trò, khóa/mở và xóa mềm. Xóa mềm giữ đơn/vé trong DB, tắt tài khoản Keycloak; không xóa vật lý. Chỉ role có thật trong realm (`SUPER_ADMIN`, `CINEMA_MANAGER`, `TICKET_STAFF`, `CONTENT_MANAGER`, `MEMBER_USER`) được chọn; màn hình hiển thị `USER` thay `MEMBER_USER`. Smoke test tạo một tài khoản tạm và để lại bản ghi `DELETED`:

```bash
CGV_TEST_ADMIN_EMAIL=... CGV_TEST_ADMIN_PASSWORD=... python3 scripts/check-admin-user-flow.py
```

Đăng nhập thường và Google vẫn được giữ; cấu hình Facebook đã bỏ. Khóa/logout Keycloak chặn login mới, nhưng JWT đã phát có thể còn hiệu lực ở dịch vụ chỉ xác thực chữ ký cho tới khi hết hạn; môi trường thật cần cơ chế kiểm thu hồi tập trung.

Chuẩn bị dữ liệu cho một lần demo:

```bash
python3 scripts/demo.py prepare
```

Script chọn suất chiếu tương lai và một ghế thực sự thuộc phòng của suất chiếu, chưa có allocation trong Booking và chưa có khóa Redis. Nếu các suất chiếu seed đều đã qua ngày, script tạo **một suất chiếu fixture dành cho demo** từ phim/phòng/giá có sẵn, bắt đầu sau khoảng một giờ. Việc này được ghi rõ bằng `created_showtime_fixture` trong `session.json`; không sửa V1/V2 và không tạo booking/payment giả.

UUID, nhãn ghế và đường dẫn output được in ra. Mỗi lần `prepare` tạo một thư mục mới `target/demo-runs/<RUN_ID>/`. `target/demo-current.json` trỏ tới lần đang chọn. Script không xóa khóa của người đang giữ ghế.

## 6. Trình diễn luồng giữ/nhả ghế

```bash
python3 scripts/demo.py smoke
```

Trình tự kiểm tra thực tế:

1. A giữ ghế: HTTP 200, Redis ghi chủ A và TTL dương, tối đa 240 giây.
2. B giữ cùng ghế: HTTP 409; chủ sở hữu vẫn là A.
3. B yêu cầu nhả ghế A: API có thể trả HTTP 200 nhưng Redis vẫn giữ khóa A; chỉ HTTP status không đủ xác nhận đã xóa khóa.
4. A nhả ghế: Redis không còn khóa.
5. B giữ lại được, sau đó B nhả ghế.

Kết quả từng bước và JSON phản hồi được lưu vào `smoke.json`. Script dọn các khóa do chính phiên demo A/B vừa tạo qua API nhả ghế. Đây là kiểm tra HTTP trên ứng dụng đang chạy, chưa tạo booking hoặc thanh toán.

## 6a. Kiểm tra ghế đã vào đơn sau TTL

Sau khi `start`, chạy `prepare` riêng cho phép thử này; không dùng ghế đã bị giữ từ lần k6 khác:

```bash
python3 scripts/demo.py prepare
python3 scripts/demo.py integrity
```

`integrity` dùng Kong, Catalog, Redis, PostgreSQL thật và hai JWT khác chủ: A giữ ghế, tạo đơn PAYMENT_PENDING/SeatClaim; rút TTL xuống 1 giây, B vẫn bị 409. Kịch bản này chỉ an toàn khi A chưa tạo Payment PENDING; nếu đã có giao dịch VNPay chưa đối soát thì không tự hủy để giải phóng. Output trong `target/demo-runs/<RUN_ID>/integrity.json`; chưa chạy lại bản JWT.

Để chạy `smoke`/`integrity`, đặt `SMOKE_TOKENS_FILE` tới JSON array chứa hai JWT hợp lệ của hai tài khoản khác nhau. `load` cần `TOKENS_FILE` là JSON array của 1.000 JWT hợp lệ từ 1.000 tài khoản khác nhau; không lưu file token trong Git. Dùng `export SMOKE_TOKENS_FILE=/path/to/two-tokens.json` và `export TOKENS_FILE=/path/to/1000-tokens.json` trước khi chạy. Script đọc `sub` để đối chiếu Redis; BE tự xác minh chữ ký. Token hết hạn sẽ làm phép thử thất bại. Payment vẫn đối chiếu chủ, giá và hạn của đơn trong DB; chưa chạy thanh toán VNPay sandbox end-to-end với bản JWT.

## 7. Chạy k6: 1.000 request tranh một ghế

Sau `prepare` và `smoke`:

```bash
python3 scripts/demo.py load
```

Kịch bản tạo 1.000 VU, mỗi VU gửi đúng một POST tới cùng showtimeId/seatId, với định danh chủ sở hữu khác nhau. Không retry, không theo redirect và không gửi request giữ ghế trong `setup`.

Tiêu chí chấp nhận, **không phải số liệu mặc định**:

- `requests = 1000`
- `success = 1`
- `conflicts = 999`
- `unexpected = 0`
- Tất cả threshold đạt; k6 exit code bằng 0.
- Redis ngay sau chạy có đúng `WINNER_USER_ID`; TTL còn dương và không quá 240 giây.

Script kiểm tra hash JAR local với JAR đang chạy trong container trước khi đo. Nếu không khớp, chạy lại `start`. Nếu một tiêu chí thất bại, script trả mã lỗi và giữ nguyên output. Một thư mục đã có output k6 không bị ghi đè: chạy `prepare` để tạo lần mới.

Các tệp trong thư mục của lần chạy:

| Tệp | Nội dung |
| --- | --- |
| `session.json` | RUN_ID, UUID suất chiếu/ghế, nhãn ghế và nguồn dữ liệu demo. |
| `smoke.json` | Phản hồi từng bước giữ/nhả ghế nếu đã chạy smoke. |
| `environment.json` | Thời điểm, hệ điều hành, CPU/RAM, tài nguyên Docker, image ID và snapshot tài nguyên. |
| `source-manifest.json`, `runtime-jar.json` | Hash source và đối chiếu JAR local/container. |
| `load-generator.json` | Phiên bản k6, đối số chạy và thời điểm bắt đầu. |
| `k6-console.log`, `k6-summary.json`, `k6-raw.json` | Console, metrics tổng hợp và mẫu đo chi tiết. |
| `result.json` | Các bộ đếm và P95/P99/request rate lấy từ k6. |
| `redis-before.json`, `redis-after.json` | Chủ sở hữu và TTL trước/sau lần chạy. |
| `verification.json` | Đối chiếu tiêu chí, người thắng và Redis; trạng thái đạt/thất bại. |

P95/P99 là thời gian HTTP của k6 qua Gateway/Booking, bao gồm gửi, chờ và nhận phản hồi; không bao gồm DNS/kết nối ban đầu trong metric `http_req_duration`. Phân vị gộp chủ yếu phản ánh 999 phản hồi xung đột nếu kịch bản đạt, không phải thời gian riêng của Lua hoặc giao dịch thanh toán.

Kết quả tham chiếu và lỗi DTO đã sửa được ghi tại [LOCAL_RUN_20261022.md](docs/LOCAL_RUN_20261022.md); các số liệu trong đó chỉ thuộc RUN_ID được nêu.

## 8. Chụp màn hình để đưa vào báo cáo

- Ảnh môi trường: `doctor` và `status`, kèm ghi nhận tài nguyên Docker Desktop.
- Ảnh demo: console của `smoke`, thấy các bước A/B và trạng thái Redis.
- Ảnh k6: console phần JSON kết quả, `WINNER_USER_ID` và phần đối chiếu Redis ngay sau chạy.

Hiển thị lại **output đã lưu** để chụp mà không chạy lại phép đo:

```bash
python3 scripts/demo.py results
```

`redis-after.json` là ảnh chụp dữ liệu ngay sau lần đo. Khi xem lại sau 240 giây, khóa live có thể đã hết hạn; điều đó không thay đổi bản ghi đã lưu. Ảnh đưa vào báo cáo phải thuộc cùng RUN_ID với bảng kết quả, không lấy ảnh của lần khác.

## 9. Lỗi thường gặp

| Hiện tượng | Cách xử lý |
| --- | --- |
| Docker daemon chưa sẵn sàng | Mở Docker Desktop, đợi Engine rồi chạy `doctor`. |
| Java không phải 17 | Chỉnh JAVA_HOME/PATH; kiểm tra cả `java -version` và `mvn -v`. |
| Cổng/container trùng | Dùng `docker ps` kiểm tra stack đang chạy; không khởi động một bản thứ hai cùng tên/cổng. |
| Build lỗi tải dependency | Kiểm tra mạng tới Maven repository; đọc lỗi build, chưa kết luận service đã sẵn sàng. |
| Gateway 502 hoặc readiness timeout | Đọc log Booking/Catalog/Kong bên dưới; kiểm tra migration và kết nối PostgreSQL/Redis. |
| Flyway checksum/schema validation lỗi | Giữ log và dữ liệu; đối chiếu migration đã áp dụng. Không xóa volume hoặc sửa lịch sử để bỏ qua lỗi. |
| Không có seed Catalog | Chờ Catalog khởi động, kiểm tra lịch sử Flyway; `prepare` cần phim/phòng/ghế có thật. |
| Ghế đã có khóa/đã có output | Chạy `prepare` để chọn ghế/lần chạy mới. |
| K6 có timeout/5xx/thiếu request | Giữ output thất bại, kiểm tra tài nguyên và log trước khi sửa/chạy lại. |
| `init-kafka-topics.sh` báo `: not found` / `set: illegal option -` | File bị checkout với xuống dòng CRLF (Windows). Repo đã có `.gitattributes` buộc `*.sh` dùng LF; với bản checkout cũ, xóa file rồi `git checkout -- scripts/init-kafka-topics.sh`. Chạy lại script và restart `debezium-connect` nếu nó đã khởi động trước khi có topic. |
| FE admin báo `Failed to fetch` khi đăng nhập | `.env` của FE admin trỏ gateway AWS. Tạo `.env.development.local` với `VITE_API_GATEWAY_URL=http://localhost:8000` rồi chạy lại `npm run dev`. |
| Đăng nhập nhân viên báo sai mật khẩu dù đúng `12345678` | Realm Keycloak được tạo từ bản export cũ, thiếu tài khoản. Dùng **Partial import** (mục "Chạy toàn bộ hệ thống"). |
| Tài khoản khách hàng nhận 403 ở trang quản trị | Đúng thiết kế: dùng tài khoản nhân viên (xem bảng "Phân quyền API"). |

```bash
docker compose --env-file .env.demo -f docker-compose-dev.yml logs --tail=100 booking-service catalog-service kong
docker exec cgv-postgres psql -U postgres -d cgv -c "SELECT version, description, success FROM flyway_booking_schema_history ORDER BY installed_rank;"
docker exec cgv-redis redis-cli PING
```

## 10. Dừng và chạy lại

```bash
python3 scripts/demo.py stop
```

Lệnh dừng các thành phần của lát cắt, giữ volume PostgreSQL/Redis và kết quả trong `target`. Lần sau dùng `start`, `prepare`, `smoke`, rồi `load`. Đừng dùng `down -v` như bước khởi động thông thường vì nó xóa dữ liệu volume.

## 11. Outbox/CDC và phạm vi mở rộng

Luồng thanh toán của BE ghi Payment/Booking và Outbox trong transaction cục bộ; Debezium đọc WAL để phát Kafka, không dùng OutboxRelay polling. Cấu hình và trình tự đăng ký connector có tại `docs/CDC_LOCAL.md`. Lát cắt giữ ghế không tự đăng ký connector hoặc thực hiện thanh toán. Không suy kết quả k6 thành bằng chứng Saga/CDC đã chạy thành công.

## 12. Các script cần dùng

Khi thử thanh toán bằng tài khoản đăng nhập, cấu hình `BREVO_API_KEY` và `EMAIL` cho NotificationService và IPN HTTPS công khai `/api/v1/payments/vnpay-ipn` tại VNPay. Return URL không thay thế IPN. `vnp_ExpireDate` theo hạn đơn; Payment còn `PENDING` thì giữ claim ghế tới khi đối soát. Email/QR lấy địa chỉ từ claim `email` của JWT (nếu có); thiếu claim này không bảo đảm gửi thư, nhưng chủ đơn xem vé trong tài khoản. Đối soát (QUERYDR) và hoàn tiền (REFUND) do admin chủ động thực hiện, xem mục "Thanh toán VNPay: đối soát, hoàn tiền và yêu cầu hủy vé"; hệ thống không tự hoàn tiền. Giao dịch còn `PENDING` sau hạn thanh toán được job đối soát tự động (5 phút/lần) hỏi lại VNPay: chỉ khi VNPay xác nhận chưa thanh toán thì giao dịch chuyển `FAILED` để nhả ghế; mọi trường hợp khác giữ nguyên chờ admin. Giao dịch hỏi xong vẫn `PENDING` (VD VNPay sandbox trả mã 99) được hỏi lại thưa dần 5, 10, 20 phút… tối đa 6 giờ/lần, nên log không lặp mỗi 5 phút; admin vẫn đối soát hoặc đánh dấu thất bại bằng tay được bất cứ lúc nào. Không dùng k6 giữ ghế làm bằng chứng thanh toán.

| Script | Vai trò | Khi nào chạy |
| --- | --- | --- |
| `scripts/demo.py` | Kiểm tra môi trường, tạo cấu hình local, build/khởi động, chuẩn bị ghế, kiểm tra HTTP và chạy k6 | Theo trình tự trong README này |
| `scripts/init-kafka-topics.sh` | Tạo topic nghiệp vụ, DLT và topic nội bộ Kafka Connect | Khi chuẩn bị Kafka/CDC theo `docs/CDC_LOCAL.md` |
| `scripts/register-outbox-cdc.py` | Đăng ký/cập nhật hai connector Outbox và đọc trạng thái | Khi chạy luồng Outbox/CDC, sau khi database/topic/worker đã sẵn sàng |

`scripts/init-keycloak-schema.sql` là SQL khởi tạo schema Keycloak khi volume PostgreSQL còn mới; Docker Compose mount và gọi qua cơ chế init của image PostgreSQL. Các migration và dữ liệu mẫu của dịch vụ nằm trong `src/main/resources/db/migration/` và được Flyway quản lý khi ứng dụng khởi động.

## 13. Chuẩn bị source và kết quả để nộp

Bộ nộp gồm tám module (bảy dịch vụ và CommonDTO), POM gốc, Dockerfile/cấu hình Docker local, các script ở trên, kịch bản `k6/seat-lock-1000.js`, README và cấu hình mẫu `.env.demo.example`. Kèm báo cáo LaTeX/PDF, ảnh được báo cáo sử dụng và bài lab. Cấu hình CDC nằm trong `debezium/`; hướng dẫn tại `docs/CDC_LOCAL.md`.

Chọn output của từng lần đo cần nộp từ `target/demo-runs/RUN_ID/`, giữ nguyên tên và nội dung để phân biệt các lần chạy. Không chép toàn bộ build cache, `.env`, `.env.demo`, credential hoặc cấu hình production vào bộ source. Chỉ sử dụng cấu hình mẫu local; thông tin nhà cung cấp ngoài được cấu hình riêng khi cần. Đóng gói và đặt tên theo quy định học phần. Các bước chạy lại vẫn là `doctor`, `init`, `start`, `prepare`, `smoke`, `load`, `results` từ thư mục Backend.
