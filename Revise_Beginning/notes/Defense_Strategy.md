# Chiến lược bảo vệ đồ án Unideas

> Mục tiêu: **> 7 điểm** (mức CREDIT 70–85, hướng tới DISTINCTION). Thời gian bảo vệ: **~30 phút / người**.
> Yêu cầu của thầy:
> 1. Mở đầu demo **các chức năng nổi bật, tự tin nhất**. Khi bị hỏi sâu phải **biết code nằm ở đâu để mở ra show**.
> 2. Mỗi chức năng phải nói được: **điểm đặc biệt là gì**, **so với đối thủ ngoài thị trường thế nào**, **mục đích / giải quyết vấn đề gì**.
> 3. Frontend dùng AI hỗ trợ được chấp nhận → nói rõ mình làm chính **backend**, review backend là trọng tâm.
>
> Code chính: `src/main/java/com/ThanhT/Final_project/` (viết tắt `…/` bên dưới).

---

## 1. Đối chiếu với thang điểm (Project_Competency_Framework → sheet "Web apps")

| Mức | Tiêu chí | Đồ án có gì |
|---|---|---|
| PASS | ≥ 10 Models + ≥ 10 Controllers | 33 entity, 21 controller ✅ |
| PASS | Complete workflow (e-learning: login → học → làm bài → kết quả → chứng chỉ) | Có **đúng flow này** ✅ |
| PASS (+) | Identity ≥ 2 role; điểm cộng: Confirm Email / Google | JWT, 3 role, email verification (V17), OAuth2 (V18) ✅ |
| PASS (+) | Shopping cart; điểm cộng: cổng thanh toán | Cart/Order + **Stripe webhook** ✅ |
| PASS (+) | Chạy được; điểm cộng: Docker / Cloud | docker-compose, GitHub Actions CI ✅ |
| Intermediate | Email sender, Media upload, DB migrations, Library (RabbitMQ…) | SMTP, S3 video (presigned URL), Flyway 21 migration, RabbitMQ ✅ |
| Intermediate | Pagination, Search & Filter, Constants/Enum | `CourseController.adminSearch` (page/size/keyword/status…), enum ✅ |
| CREDIT | Global Error Handling | `GlobalExceptionHandler` + `AuthenticationEntryPoint` ✅ |
| CREDIT | AI Agent | AI moderation + phát hiện khẩn cấp (ai-service, Groq) ✅ |
| **DISTINCTION** | **Creative Idea — ví dụ "hệ thống block chain"** | **Chứng chỉ NFT soulbound trên Polygon** ✅ |

**Còn thiếu ở CREDIT (không bắt buộc):** QR code, Excel import/export, Stored procedure.
Hai món rẻ, hợp ngữ cảnh nếu còn thời gian sau khi ôn:
- [ ] QR code trên trang chứng chỉ → dẫn tới trang xác minh
- [ ] Xuất thống kê admin ra Excel

---

## 2. Câu chuyện xuyên suốt

> **"Chứng chỉ online hiện nay không chứng minh được gì. Unideas làm cho chứng chỉ có giá trị thật:
> học viên phải *xem thật* (chống tua) → *làm bài thật* (chống gian lận) → nhận chứng chỉ *không làm giả được* (NFT).
> Thêm vào đó, cộng đồng học tập *an toàn* nhờ AI."**

4 chức năng trọng tâm **nối với nhau**: điều kiện mint NFT = xem hết video (tính năng 1) **và** pass bài FINAL (tính năng 2).

---

## 3. Bốn chức năng trọng tâm

Mỗi chức năng: **Vấn đề → So với đối thủ → Code để show → Điểm yếu nên tự nói**.

### ⭐ 3.1 Chống tua video (anti-skip / strict progress)

**Vấn đề:** chứng chỉ dựa trên "xem hết video". Tua được hoặc tự tick hoàn thành → chứng chỉ vô nghĩa.

**So với đối thủ:**
- Udemy (bản thường): học viên có thể **tự tick ô "hoàn thành"** cạnh bài giảng, và chứng chỉ chỉ yêu cầu mọi mục được đánh dấu hoàn thành → về lý thuyết lấy được chứng chỉ mà không xem.
- Udemy **Business** thì đã chặn tick thủ công → nói chính xác như vậy, **không** nói chung chung "Udemy không có".
- Nguồn: https://support.udemy.com/hc/articles/229607188 , https://business-support.udemy.com/hc/articles/13302587726615

**Code để show:** `…/service/implementation/CourseVideoServiceImpl.java`
- `recordProgress()`, `boundWatchedSeconds()`; migration `V4__video_progress_integrity.sql` (cột `last_reported_at`), `V6__course_strict_progress.sql`
- Client báo `watchedSeconds` ~8s/lần. **Server không tin client**:
  - lần đầu tối đa `FIRST_REPORT_MAX_SECONDS = 15`
  - các lần sau chỉ tăng theo **thời gian thực đã trôi** (từ `last_reported_at`) + `REPORT_GRACE_SECONDS = 10`
  - không cho lùi tiến độ (`Math.max`)
- Hoàn thành video khi ≥ **90%**; mở khoá bài sau khi xem liên tục ≥ **98%** (`firstPassCompleted`) + đã qua quiz (`isQuizPending`).
- **Strict mode** do giảng viên bật/tắt. Comment dòng ~246–254: vì sao **không** ghi cứng `firstPassCompleted = true` khi strict đang tắt (nếu ghi, giảng viên bật lại strict thì học viên vẫn vĩnh viễn được mở khoá). → giải thích được chỗ này là ăn điểm.

**Điểm yếu nên tự nói:** để tab chạy rồi bỏ đi vẫn được tính → hệ thống chứng minh *thời gian đã trôi*, không chứng minh *sự chú ý*.

---

### ⭐ 3.2 Bài thi chống gian lận + tự nộp bài

**Vấn đề:** thi online dễ gian lận: mở tab tra đáp án, chép đề, sửa giờ máy, tắt mạng để câu giờ.

**So với thị trường:**
- Chống gian lận thường là **sản phẩm riêng, trả phí** gắn thêm vào LMS (vd Respondus LockDown Browser — trình duyệt riêng chặn web/app/màn hình phụ/máy ảo khi thi trên Canvas).
- Unideas **tích hợp sẵn** một lớp nhẹ theo hướng **phát hiện + ghi nhận**, không chặn cứng — hướng được dùng trong ngành (vd Testlify coi chuyển tab là sự kiện được theo dõi để người chấm xem, không phải chặn cứng).
- Nguồn: https://atg.fas.harvard.edu/respondus.md , https://testlify.com/lockdown-browser/

**Code để show:** `…/service/implementation/ExamServiceImpl.java`
- `start()`:
  - kiểm tra đã ghi danh, không có lượt đang làm, chưa vượt `maxAttempts`
  - rút **ngẫu nhiên N câu** từ ngân hàng đề, **xáo thứ tự đáp án**
  - **snapshot** câu hỏi vào `ExamAttemptQuestionEntity` (V9) → mỗi người 1 đề khác nhau; giảng viên sửa đề không ảnh hưởng bài đang làm
- `answer()`: **mỗi lần chỉ trả 1 câu**, không quay lại; **không bao giờ gửi đáp án đúng** xuống client.
- Hạn giờ dùng `Instant` (UTC) do **server giữ** (V12) → sửa giờ máy vô tác dụng.
- `@Scheduled(fixedRate = 60000) autoSubmitExpiredAttempts()`: quét mỗi phút, **tự nộp** bài hết giờ → tắt mạng / đóng tab vẫn bị chấm.
- `recordProctorEvent()`: đếm `TAB_HIDDEN`, `FULLSCREEN_EXIT`, ghi log COPY/PASTE → giảng viên xem ở `instructorAttempts()`.
- `submit()` **idempotent**: gọi lại không chấm lại.

**Điểm yếu nên tự nói:** sự kiện proctor do frontend báo → tắt JS / dùng điện thoại thứ 2 là qua mặt. Đây là lớp *răn đe + ghi nhận*, không thay giám sát camera.

---

### ⭐ 3.3 Chứng chỉ NFT soulbound (Polygon) + đăng nhập bằng ví (SIWE)

**Vấn đề:** chứng chỉ PDF dễ làm giả; giá trị phụ thuộc nền tảng còn tồn tại.

**So với đối thủ:** Udemy tự nói mình **không phải tổ chức được kiểm định**, chứng chỉ không dùng cho kiểm định chính thức.
Nguồn: https://support.udemy.com/hc/articles/14291607637015-Certificates-of-Completion-Frequently-Asked-Questions

**Unideas khác:** chứng chỉ là token trên blockchain → **ai cũng xác minh được** bằng địa chỉ ví, **không sửa / giả được**, **không chuyển nhượng được** (không mua bán).

**Code để show:**
- `contracts/contracts/UnideasCertificate.sol`
  - ERC-721, `mint` chỉ `onlyOwner`
  - ghi đè `_update`: `require(from == address(0) || to == address(0), "Soulbound: non-transferable")` → **1 dòng** làm token không chuyển nhượng được (chỉ cho mint và burn)
- `…/service/implementation/CertificateServiceImpl.java`
  - `tryRequestMint()`: điều kiện = `enrollment.completedAt != null` (xem hết video) **và** pass FINAL exam nếu khoá có → **nối với 3.1 + 3.2**. Idempotent: mỗi (user, course) 1 chứng chỉ.
  - Mint **bất đồng bộ qua RabbitMQ**: `publishMintRequested` → `handleMintRequested` → `mintOnChain` (gọi blockchain chậm vài giây, có thể lỗi → không bắt user chờ).
  - Trạng thái: `PENDING_MINT` → `MINTED` / `PENDING_WALLET` (chưa có ví, liên kết ví xong tự mint lại qua `retryPendingWalletCertificates`) / `FAILED` (admin `retryMint`).
  - `verifyByWallet()`: trang xác minh công khai.
- `…/service/implementation/WalletAuthServiceImpl.java`
  - nonce → user ký message bằng ví → `recoverAddress` → chứng minh sở hữu ví **không cần mật khẩu**
  - `rotateNonce` sau mỗi lần dùng → chống replay; `requireFreshNonce` kiểm tra hạn

---

### ⭐ 3.4 AI kiểm duyệt + cảnh báo khẩn cấp realtime có leo thang SLA

**Vấn đề:** diễn đàn khoá học có spam / nội dung độc hại; nghiêm trọng hơn có thể có học viên đăng nội dung **nguy hiểm thật** (ý định tự hại, cấp cứu y tế) mà không ai thấy kịp.

**Code để show:**
- `ai-service/app/main.py` (Python FastAPI + Groq): `/api/v1/moderate`, `/api/v1/detect-urgency` — prompt định nghĩa rõ thế nào là khẩn cấp / không khẩn cấp.
- `…/service/implementation/CoursePostServiceImpl.java`: gọi AI **đồng bộ trước khi lưu** → bài vi phạm không bao giờ hiện ra (`APPROVED` / `REJECTED`, `isUrgent`).
- Bài khẩn cấp → **RabbitMQ** (`UrgencyEventProducer`) → `mq/urgency/UrgentNotificationListener` → **WebSocket STOMP** (`SimpMessagingTemplate`) tới giảng viên ngay lập tức.
- `…/service/implementation/UrgencyServiceImpl.java` → `@Scheduled escalateOverdueAlerts()`: giảng viên không acknowledge trong `sla_minutes` → gửi email leo thang. Comment: không dùng delayed message vì Amazon MQ không hỗ trợ delayed-exchange → quét định kỳ (cùng pattern với auto-submit bài thi).
- **Fail-open có chủ đích:** AI lỗi → coi là không khẩn cấp, không chặn đăng bài (tránh làm phiền giảng viên vô ích và không chặn người dùng). Phải giải thích được đánh đổi này.

---

## 4. Phần nền tảng (show khi bị hỏi, không trình bày dài)

- **Auth (Day 1):** JWT + refresh token rotate, Argon2, OAuth2, email verification → xem `notes/Day1_Auth.md`.
- **Thanh toán Stripe:** `…/service/implementation/PaymentServiceImpl.handleStripeWebhook()`
  - xác minh chữ ký webhook (`stripeGateway.parseWebhookEvent`)
  - **idempotent**: `order.getStatus() == PAID` thì `return` → Stripe gửi lại webhook không ghi 2 lần
  - lưu `rawWebhookPayload` để đối soát
  - đi tiếp qua RabbitMQ (`OrderPaidListener`) để ghi danh
  - câu hay bị hỏi: *"Stripe gọi webhook 2 lần thì sao?"*
- **Hạ tầng:** Docker, CI, Flyway, S3 presigned URL (upload thẳng lên S3, không đi qua server).

---

## 5. Phân bổ 30 phút

| Phút | Nội dung |
|---|---|
| 0–2 | Vấn đề: chứng chỉ online không đáng tin → giới thiệu Unideas + câu chuyện |
| 2–5 | Demo nhanh flow đầy đủ: đăng ký → mua (Stripe) → học → thi → nhận NFT |
| 5–17 | **4 chức năng trọng tâm**, ~3 phút/cái: *vấn đề → so với đối thủ → demo → mở code* |
| 17–19 | Kiến trúc: Spring Boot + RabbitMQ + AI service Python + smart contract + S3; Docker/CI |
| 19–30 | Hỏi đáp |

**Chuẩn bị trước buổi bảo vệ:**
- [ ] Mở sẵn tab IntelliJ ở đúng method cho từng chức năng (không tìm file lúc bảo vệ)
- [ ] Dữ liệu demo sẵn: 1 khoá học có strict mode + quiz + FINAL exam, 1 học viên đã liên kết ví
- [ ] Ví MetaMask / explorer Polygon mở sẵn để show token
- [ ] Tập nói câu chuyện mở đầu trong 2 phút

---

## 6. Lộ trình ôn theo Day

| Day | Chức năng | Mức ôn |
|---|---|---|
| 1 | Auth | ✅ xong (`notes/Day1_Auth.md`) |
| **2** | Course, video S3, enrollment, Cart/Order/**Stripe** | **Sâu** (Stripe webhook); vừa (CRUD, cart) |
| **3** | **Quiz / Exam chống gian lận** + **chống tua video** (commit `93f5976`) | **Rất sâu** |
| **4** | **NFT + SIWE** | **Rất sâu** |
| **5** | **AI moderation + urgency** | **Sâu** |
| 6 | Notification, email verification, OAuth2 | Vừa |
| 7 | Rating / stats, suspend, profile | Nhẹ |

Day 2 (chỉ backend, chia nhỏ):
- **2A** `6c8a459` + `b8b6f0a` + `e44dfd6`: course catalog, S3 video, free enrollment, `/courses/mine`, sửa lộ exception message
- **2B** `8eaf465` + `9798ad8`: cart, order, Stripe webhook + bản sửa webhook bị bỏ sót event (`deserializeUnsafe`)
- **2C** `d4df4d7`: admin tạo Instructor/Admin (`UserController`); `3ff4086` Postman (tuỳ chọn)
- Frontend `625eca7`, `5996587` (97 file, ~12k dòng): **không ôn theo commit** — chép nguyên frontend vào cuối, chỉ cần đủ để demo.

⚠️ Chống tua video **không nằm ở Day 2** — nằm ở commit `93f5976` (Day 3, cùng lecture quiz).
