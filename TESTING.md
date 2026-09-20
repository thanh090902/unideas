# Hướng dẫn test / regression — Unideas

Tài liệu này để tự test lại **toàn bộ** hệ thống đã build tính đến hiện tại:

- **Tuần 1**: Auth, Course catalog, S3 video, Enrollment, Cart, Order, Payment, User management
- **Module 08**: Quiz cuối bài giảng, chống tua video (anti-skip), kiểm tra giữa/cuối kỳ có chống gian lận
- **Tuần 2**: Liên kết ví MetaMask, đăng nhập bằng ví, chứng chỉ NFT tự động mint trên Polygon Amoy
- **Tuần 3**: Thảo luận khoá học có AI kiểm duyệt (moderate) + phát hiện khẩn cấp (detect-urgency), hàng đợi cảnh báo cho giảng viên, cảnh báo realtime qua WebSocket/STOMP, escalation email khi quá hạn SLA
- **Tuần 4 (deploy)**: đã deploy thật lên production, $0/tháng — xem Mục 0.5 để biết URL và cách test trực tiếp trên production thay vì chỉ localhost

Có 2 cách test:
- **Mục A — qua giao diện thật (khuyến nghị)**: dùng trình duyệt, đi qua từng ngóc ngách của web theo checklist bên dưới.
- **Mục B — qua Postman/API trực tiếp**: chỉ cover **Tuần 1** (xem lưu ý ở Mục B) — Module 08 và Tuần 2 chưa có trong bộ Postman, test 2 phần đó qua UI hoặc curl.

**Test ở đâu — production hay local?** Từ khi deploy xong (xem 0.5), khuyến nghị test thẳng trên **production** (`https://unideas.vercel.app`) làm mặc định — đó chính là môi trường sẽ demo trước hội đồng, test ở đó phát hiện đúng vấn đề thật sự tồn tại. Chỉ dùng local (0.1-0.4) khi cần debug sâu 1 lỗi cụ thể hoặc test tính năng cần `GROQ_API_KEY`/dữ liệu nhạy cảm chưa muốn đưa lên production.

### 0.0. Kết quả regression toàn diện gần nhất — 20/09/2026

Chạy lại **toàn bộ** hệ thống từ A-Z (tự động những gì tự động được, thủ công phần còn lại), kết quả:

| Lớp | Kết quả |
|---|---|
| Backend unit test | ✅ 134/134 pass |
| AI service (pytest) | ✅ 8/8 pass |
| Smart contract (Hardhat) | ✅ 4/4 pass |
| Frontend type-check + `next build` | ✅ sạch, 23 route build đúng |
| Frontend ESLint | ⚠️ 12 lỗi cảnh báo React 19 mới (`setState` trong `useEffect`, truy cập `ref` lúc render) ở `VideoPlayer.tsx`, `ThemeToggle.tsx`, `QuizPanel.tsx` — **không phải bug chức năng** (build/test vẫn qua), là nợ kỹ thuật để dành sửa sau, không chặn demo |
| API production (curl, ~30 endpoint) | ✅ Auth, Category, User, Course, Video, Enrollment, Quiz, Exam (kể cả proctor-event), Cart, Wallet nonce, Certificate verify, Discussion, Urgency — tất cả đúng |
| Checkout Stripe thật (browser, production) | ✅ Thêm giỏ → Stripe Checkout thật (thẻ 4242) → webhook → order `PAID` → tự động ghi danh — không can thiệp tay |
| WebSocket urgency (browser, production) | ✅ Trạng thái "Live", không lỗi console |
| Anti-skip video | ✅ Xác nhận đúng thiết kế: báo `watchedSeconds` nhảy thẳng 0→120s trong 1 lần bị hệ thống giới hạn lại (không cho "tua giả"), đúng như tài liệu A.5 mô tả |

**Không phát hiện bug chức năng nào.** Vài lần tưởng lỗi lúc test hoá ra do tự gõ sai HTTP method (`PUT` thay vì đúng `PATCH` cho update course/complete video) — ghi lại ở đây để nếu bạn tự test bằng curl/Postman thì nhớ đúng method, tránh tưởng nhầm là bug.

---

## 0. Chuẩn bị môi trường

### 0.1. Khởi động hạ tầng + 2 server

```bash
docker compose up -d              # Postgres + RabbitMQ
```

Kiểm tra RabbitMQ khoẻ mạnh trước khi test (ảnh hưởng tới enrollment-sau-thanh-toán và mint chứng chỉ):
```bash
docker inspect unideas-rabbitmq --format='{{.State.Health.Status}}'   # phải ra "healthy"
# nếu ra "unhealthy": docker restart unideas-rabbitmq, rồi khởi động lại backend
```

Backend (cần đủ biến môi trường nếu muốn test **hết mọi tính năng** — xem 0.3):
```bash
./mvnw spring-boot:run
```
Chờ tới dòng `Started FinalProjectApplication`.

Frontend (terminal khác):
```bash
cd frontend && npm run dev
```
Mở trình duyệt: `http://localhost:3000`.

AI service (terminal khác — **chỉ cần cho Tuần 3**: thảo luận, moderate, detect-urgency; các tính năng khác không đụng tới service này):
```bash
cd ai-service
source .venv/bin/activate   # lần đầu: python3 -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```
Không set `GROQ_API_KEY` (xem 0.3) thì service vẫn chạy bình thường, nhưng mọi bài đăng sẽ **fail-open**: tự động APPROVED và không urgent (xem Mục F) — moderate/detect-urgency thật cần key thật.

### 0.2. Tạo tài khoản Admin đầu tiên (chỉ 1 lần cho mỗi DB mới)

`POST /users` (tạo Instructor/Admin) cần token ADMIN — nhưng chưa có ADMIN nào thì không đăng nhập được, bài toán con gà quả trứng chỉ xảy ra đúng 1 lần:

```bash
# 1. Đăng ký 1 tài khoản STUDENT bình thường qua UI (/register), ví dụ username "admin1"
# 2. Promote đúng tài khoản đó lên ADMIN (chỉ lần này thôi):
docker exec -i unideas-postgres psql -U unideas -d unideas -c \
  "UPDATE users SET role='ADMIN' WHERE username='admin1';"
```
Từ đây, mọi Instructor/Admin khác được tạo qua `/admin/users` (đăng nhập bằng `admin1`), không cần SQL nữa.

### 0.3. Biến môi trường cần cho từng nhóm tính năng

Không set gì cả thì app vẫn chạy, các mục dưới đây sẽ lỗi **có kiểm soát** (không crash) — không phải bug.

| Tính năng | Biến cần set | Không set thì sao |
|---|---|---|
| Upload video/ảnh bìa (S3) | `AWS_REGION`, `AWS_S3_BUCKET`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | Lỗi 500 rõ ràng khi presign |
| Thanh toán Stripe thật | `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` | `code:8001 PAYMENT_PROVIDER_ERROR` khi checkout |
| Mint chứng chỉ NFT thật | `WEB3_RPC_URL`, `WEB3_CHAIN_ID`, `WEB3_CONTRACT_ADDRESS`, `WEB3_RELAYER_PRIVATE_KEY` | Certificate ở lại trạng thái `FAILED`, log backend ghi rõ lý do (không crash app) |
| AI moderate/detect-urgency thật (`ai-service`) | `GROQ_API_KEY` (biến môi trường thật khi chạy `uvicorn`, `ai-service` không tự đọc `.env.local` của backend) | Mọi bài đăng tự động APPROVED + không urgent (fail-open) — xem Mục F |

Ví dụ set đủ (thay giá trị thật của bạn) — khuyến nghị lưu vào 1 file `.env.local` ở gốc project (đã có trong `.gitignore`, không bao giờ lên Git) rồi `source .env.local` mỗi lần khởi động backend, thay vì gõ tay/dán lại secret nhiều lần:
```bash
export AWS_REGION=ap-southeast-1
export AWS_S3_BUCKET=<bucket-cua-ban>
export AWS_ACCESS_KEY_ID=<...>
export AWS_SECRET_ACCESS_KEY=<...>

export STRIPE_SECRET_KEY=sk_test_...
export STRIPE_WEBHOOK_SECRET=whsec_...
# lấy webhook secret bằng: stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe

export WEB3_RPC_URL=https://polygon-amoy.drpc.org
export WEB3_CHAIN_ID=80002
export WEB3_CONTRACT_ADDRESS=<dia-chi-contract-da-deploy>
export WEB3_RELAYER_PRIVATE_KEY=<private-key-vi-relayer>   # KHONG BAO GIO commit gia tri that vao repo
```

### 0.4. Riêng Stripe — `stripe listen` phải chạy XUYÊN SUỐT lúc test checkout

⚠️ **Đây là nguồn lỗi hay gặp nhất khi test thanh toán** — không phải bug, mà là đặc điểm của cách test Stripe ở máy cá nhân, dễ quên vì backend vẫn chạy bình thường không báo lỗi gì cả.

`stripe listen` là 1 tiến trình **tạm thời**, không tự khởi động lại cùng máy/terminal. Nó có nhiệm vụ chuyển tiếp sự kiện thanh toán thật từ Stripe về `localhost:8080` — không có nó, checkout vẫn tạo được link thanh toán và thanh toán vẫn **thành công thật bên phía Stripe**, nhưng backend **không bao giờ biết** để tự động chuyển order sang `PAID` và ghi danh — order sẽ kẹt ở `PENDING` mãi mãi, trông giống hệt bug.

**Trước mỗi phiên test có liên quan tới checkout**, kiểm tra:
```bash
ps aux | grep "stripe listen" | grep -v grep
```
Nếu không thấy gì, mở 1 terminal riêng và để nó chạy xuyên suốt cả phiên test (đừng đóng terminal này):
```bash
stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe
```

**Nếu phát hiện có order bị kẹt PENDING dù đã thanh toán xong** (do `stripe listen` lỡ bị tắt giữa chừng) — không cần thanh toán lại từ đầu, chỉ cần gửi lại đúng sự kiện đó sau khi `stripe listen` đã chạy lại:
```bash
# 1. Tìm session ID bị kẹt (cột provider_session_id trong bảng orders, hoặc xem trong Stripe Dashboard > Payments)
# 2. Xác nhận Stripe thực sự đã nhận tiền:
stripe checkout sessions retrieve cs_test_xxx | grep payment_status   # phải ra "paid"
# 3. Tìm đúng event id tương ứng:
stripe events list --type checkout.session.completed --limit 10
# 4. Gửi lại đúng event đó (KHÔNG dùng "stripe trigger" - lệnh đó tạo dữ liệu GIẢ, sẽ không khớp order thật):
stripe events resend evt_xxx
```

### 0.5. Production đã deploy thật — $0/tháng, không dùng AWS App Runner/RDS

Đã deploy xong 19/09/2026, live-verify toàn bộ (đăng ký → mua khoá qua Stripe thật → webhook → auto-enroll → discussion → AI moderate) đều pass trên đúng các URL dưới đây, không phải localhost:

| Thành phần | Nền tảng | URL |
|---|---|---|
| Frontend | Vercel | https://unideas.vercel.app |
| Backend | Render | https://unideas-backend.onrender.com |
| AI service | Render | https://unideas-ai-service.onrender.com |
| Database | Neon (Postgres) | không public, chỉ backend truy cập qua connection string |
| Message queue | CloudAMQP (RabbitMQ) | không public, chỉ backend truy cập |
| Video/ảnh/metadata NFT | AWS S3 (giữ nguyên, không đổi) | bucket `unideas-dev-thanhthai-2026` |

**Đánh đổi duy nhất so với hạ tầng trả phí**: Render free tier "ngủ" sau 15 phút không có request — lần gọi đầu tiên sau khi ngủ mất thêm ~20-40 giây để "đánh thức" (cold start), không phải bug. Mở trước vài phút nếu demo trực tiếp trước hội đồng.

**Test trên production thay vì localhost**: mọi checklist ở Mục A bên dưới áp dụng y hệt, chỉ đổi `http://localhost:3000` → `https://unideas.vercel.app`. Không cần `stripe listen` nữa — webhook đã trỏ thẳng vào backend Render qua 1 endpoint riêng tạo trên Stripe Dashboard (test mode), signing secret khác với secret dùng cho `stripe listen` local.

**Xem lại toàn bộ các bước dựng hạ tầng** (IAM/không cần IAM ở đây, tạo tài khoản Neon/CloudAMQP/Render/Vercel, biến môi trường, xử lý sự cố Root Directory/Framework Preset...) trong artifact "Unideas Deploy Runbook" đã publish cùng dự án này.

---

## A. Test qua giao diện — checklist từng ngóc ngách

Đi theo đúng thứ tự dưới đây (mỗi phần phụ thuộc dữ liệu tạo ở phần trước). Tài khoản mẫu dùng xuyên suốt: `admin1` (đã tạo ở 0.2), `instructor1`, `student1`.

### A.1. Auth — đăng ký / đăng nhập / đăng xuất

- [ ] `/register` — đăng ký tài khoản mới → tự động chuyển vào app, role mặc định STUDENT.
- [ ] Đăng ký lại **cùng email/username** → báo lỗi rõ ràng (đã tồn tại), không crash.
- [ ] `/login` — đăng xuất rồi đăng nhập lại đúng tài khoản vừa tạo.
- [ ] Đăng nhập sai mật khẩu → báo lỗi rõ ràng.
- [ ] Đăng xuất (menu dropdown góc phải) → quay lại trang chủ ở trạng thái chưa đăng nhập.

### A.2. Trang chủ — tìm kiếm & lọc khoá học

- [ ] Ô tìm kiếm theo tên khoá học — lọc đúng.
- [ ] Dropdown chọn category — lọc đúng.
- [ ] Tick **"Show free courses only"** — chỉ hiện khoá miễn phí.
- [ ] Kết hợp cả 3 filter cùng lúc — kết quả giao đúng cả 3 điều kiện.

### A.3. Instructor — tạo & quản lý khoá học

Đăng nhập `admin1` → `/admin/users` → tạo `instructor1` (role Instructor) → đăng xuất → đăng nhập `instructor1`.

**Tạo khoá học:**
- [ ] `/instructor` → **Create course** → điền form, chọn radio **Free** hoặc **Paid** (Paid hiện thêm ô giá) → tick/bỏ tick **"Require students to watch lectures in order"** (strict progress).
- [ ] Vào trang sửa khoá vừa tạo — xác nhận các field đã lưu đúng.

**Ảnh bìa (thumbnail):**
- [ ] Trong trang sửa khoá → bấm **Upload image** → chọn 1 file ảnh từ máy → ảnh hiện lên preview và lưu lại (reload trang vẫn còn).

**Video:**
- [ ] Upload 1 video (cần đã set `AWS_*`, xem 0.3) → xác nhận video xuất hiện trong danh sách với đúng thời lượng.
- [ ] Bấm icon bút chì cạnh video → sửa tên video → lưu → tên đổi đúng.
- [ ] Bấm icon thùng rác cạnh video → xác nhận popup → xoá → video biến mất khỏi danh sách (và quiz gắn với video đó, nếu có, cũng biến mất).
- [ ] Toggle **strict progress** (bật/tắt) → lưu → xác nhận trang sinh viên phản ánh đúng thay đổi (xem A.6).

**Publish:**
- [ ] Bấm **Publish** → quay lại `/instructor` xác nhận trạng thái đổi thành Published.
- [ ] Khoá học Published xuất hiện trên trang chủ (kể cả khi chưa đăng nhập).

**Kiểm tra quyền sở hữu:**
- [ ] Tạo thêm `instructor2` qua `/admin/users` → đăng nhập bằng `instructor2` → thử sửa course của `instructor1` (gọi trực tiếp URL `/instructor/courses/<uuid-cua-instructor1>`) → phải bị từ chối (403).

### A.4. Student — mua khoá học & học

Đăng ký/đăng nhập `student1`.

**Ghi danh khoá free:**
- [ ] Vào 1 khoá **free** → **Enroll** → chuyển vào `/my-learning`, thấy khoá vừa học.
- [ ] Enroll lại lần 2 cùng khoá → báo lỗi "đã ghi danh rồi", không tạo trùng.

**Giỏ hàng & thanh toán khoá có phí:**
- [ ] Vào 1 khoá **có phí** → **Add to cart** → `/cart` → xác nhận tổng tiền đúng.
- [ ] Xoá 1 item khỏi giỏ → cập nhật đúng.
- [ ] **Checkout** (trước tiên xác nhận `stripe listen` đang chạy — xem 0.4, không thì bước dưới sẽ kẹt ở PENDING):
  - Chưa cấu hình Stripe: lỗi rõ ràng, không crash (đúng kỳ vọng).
  - Đã cấu hình Stripe test key + `stripe listen` đang chạy: chuyển sang Stripe Checkout thật, thẻ test `4242 4242 4242 4242`, ngày hết hạn tương lai bất kỳ, CVC bất kỳ → quay lại `/checkout/success` → khoá học tự động xuất hiện trong `/my-learning` (thường mất vài giây, không tức thì).
- [ ] `/orders` — thấy order vừa tạo, đúng status; bấm vào xem chi tiết `/orders/[id]`.

### A.5. Student — xem video, tiến độ, chống tua (Module 08)

Vào `/learn/[uuid]` của 1 khoá đã ghi danh và có ít nhất 1 video thật.

- [ ] Video phát được, tua **lùi** thoải mái.
- [ ] Khi khoá học đang **bật strict progress**: thử kéo thanh tiến trình tua **tới** phần chưa xem → bị chặn (con trỏ đổi thành "không cho phép", không tua được).
- [ ] Xem hết 1 video (để chạy tới cuối, không tua) → tua tự do 2 chiều được mở khoá cho video đó.
- [ ] Đổi tốc độ phát (0.5x - 2x) — hoạt động đúng, không phá vỡ chặn tua.
- [ ] Rời trang giữa chừng rồi quay lại — % tiến độ được giữ đúng (không mất, không tự nhảy lên 100%).
- [ ] Khi khoá học **tắt strict progress**: tua tự do thoải mái ngay từ đầu, không bị chặn gì.
- [ ] **Test lại đúng bug đã từng gặp và sửa**: tắt strict progress → tua thoải mái → giảng viên bật lại strict progress → vào lại video (dùng 1 video MỚI chưa từng xem, vì video cũ đã lỡ mở khoá vĩnh viễn) → xác nhận tua tới bị chặn lại đúng như video chưa từng tắt.

### A.6. Student — quiz cuối bài giảng (Module 08)

Cần giảng viên đã tạo quiz cho video đó trước (xem A.10).

- [ ] Câu hỏi quiz **luôn hiển thị** ngay cả khi chưa xem xong video.
- [ ] Nút **Submit** bị khoá (kèm giải thích) khi video **chưa xem xong**.
- [ ] Xem xong video (≥ 90%) → nút Submit **mở khoá ngay, không cần reload trang**.
- [ ] Nộp bài → thấy điểm + đáp án đúng/sai ngay lập tức, có hiệu ứng.
- [ ] Làm lại quiz nhiều lần — không giới hạn, không bị phạt điểm.
- [ ] Nếu khoá học có video sau yêu cầu làm quiz video trước: chưa làm quiz video trước → video sau bị khoá (icon ổ khoá + thông báo).

### A.7. Student — kiểm tra giữa/cuối kỳ (Exam, Module 08)

Cần giảng viên đã tạo đề Midterm/Final (xem A.11).

- [ ] `/learn/[uuid]` → bấm nút **Exams** → thấy danh sách đề thi kèm thời gian, điểm đạt, số lượt còn lại.
- [ ] Bấm **Start exam** → (đồng ý fullscreen nếu trình duyệt hỏi) → thấy câu hỏi đầu tiên + đồng hồ đếm ngược.
- [ ] Trả lời từng câu → bấm **Next question** → **không thể quay lại câu trước** (kiểm tra không có nút Back).
- [ ] Câu cuối cùng → nút đổi thành **Submit exam** → nộp bài → thấy điểm số + Pass/Fail ngay.
- [ ] Quay lại danh sách đề thi → "attempts used" tăng đúng 1.
- [ ] Dùng hết **số lần làm tối đa** → nút chuyển thành "No attempts left", không bấm được nữa.
- [ ] **Test hành vi chống gian lận** (trong lúc đang làm bài, trước khi nộp): chuyển sang tab khác rồi quay lại, và nhấn Esc thoát fullscreen — bài làm **không bị gián đoạn** gì (chỉ ghi nhận âm thầm, xem A.11 để kiểm tra giảng viên thấy được).
- [ ] **Test hết giờ tự động nộp**: tạo 1 đề Time limit = 1 phút (giảng viên), Start nhưng không làm gì, đợi 1-2 phút → giảng viên xem dashboard (A.11) thấy trạng thái tự chuyển **AUTO_SUBMITTED**.

### A.8. Student — chứng chỉ NFT & liên kết ví (Tuần 2)

**Liên kết ví (cần cài MetaMask trên trình duyệt đang test):**
- [ ] Menu dropdown → **Profile** → bấm **Connect MetaMask** → MetaMask hiện popup xin kết nối → đồng ý.
- [ ] MetaMask hiện popup xin ký 1 tin nhắn (không phải giao dịch, không tốn phí gas) → ký → trang báo "Wallet linked successfully", hiện đúng địa chỉ ví.
- [ ] Reload trang `/profile` → trạng thái ví vẫn hiện đã liên kết (không mất sau reload).
- [ ] Thử liên kết **cùng 1 địa chỉ ví đó** bằng 1 tài khoản Unideas khác → phải bị từ chối (địa chỉ đã được liên kết với tài khoản kia).

**Hoàn thành khoá học → nhận chứng chỉ:**
- [ ] Hoàn thành 100% 1 khoá học đã có wallet liên kết từ trước (xem hết mọi video, và nếu khoá có Final exam thì phải pass luôn).
- [ ] Menu dropdown → **My Certificates** → thấy chứng chỉ trạng thái đang mint (`PENDING_MINT`), sau vài giây đến vài chục giây chuyển thành **Issued** (đã có `WEB3_RELAYER_PRIVATE_KEY` thật) hoặc **Failed** kèm gợi ý (chưa cấu hình Web3 — xem 0.3).
- [ ] Chứng chỉ **Issued** → bấm **View on block explorer** → mở đúng trang PolygonScan Amoy của giao dịch mint.
- [ ] **Test trường hợp hoàn thành khoá TRƯỚC KHI liên kết ví**: hoàn thành 1 khoá khác bằng 1 tài khoản CHƯA liên kết ví → vào My Certificates thấy trạng thái **"Waiting for wallet"** → sau đó mới liên kết ví ở Profile → quay lại My Certificates → chứng chỉ tự động chuyển sang mint mà không cần làm gì thêm.

**Trang xác thực công khai (không cần đăng nhập):**
- [ ] Mở trình duyệt ẩn danh (hoặc đăng xuất) → vào `/certificates/verify?wallet=<dia-chi-vi-vua-mint>` → thấy đúng thông tin chứng chỉ (tên khoá học, tên sinh viên, token ID, link block explorer) mà **không cần đăng nhập**.
- [ ] Trang tự hiện mã QR — quét bằng điện thoại (hoặc app quét QR bất kỳ) mở đúng lại chính URL đó.
- [ ] Nhập 1 địa chỉ ví bất kỳ **chưa từng mint gì** → báo "No minted certificates found", không lỗi.
- [ ] Đăng nhập bằng web3 (thử nghiệm thêm nếu muốn): xem lại tài liệu — `/auth/web3/nonce` + `/auth/web3/verify` cho phép đăng nhập thẳng bằng chữ ký ví, không cần username/password (hiện chưa có nút riêng trên UI, test qua curl nếu cần — xem Mục B.3).

### A.9. Admin — quản trị

- [ ] `/admin/categories` — tạo category mới → xuất hiện trong danh sách và trong dropdown khi Instructor tạo course.
- [ ] `/admin/orders` — lọc theo status (PENDING/PAID/FAILED/CANCELLED/REFUNDED) → đúng.
- [ ] `/admin/users` — lọc theo role → `student1`/`instructor1`/`admin1` hiện đúng; tạo thêm 1 Instructor/Admin mới qua form.
- [ ] **Retry mint chứng chỉ FAILED**: chưa có nút trên UI — dùng curl (cần token admin):
  ```bash
  curl -X POST http://localhost:8080/api/v1/certificates/<uuid-chung-chi>/retry-mint \
    -H "Authorization: Bearer <admin-token>"
  ```

### A.10. Instructor — tạo quiz cho video (Module 08)

- [ ] Trong trang sửa khoá học → cạnh 1 video → bấm biểu tượng quiz → thêm câu hỏi (2-6 đáp án mỗi câu), tick đáp án đúng → **Save quiz**.
- [ ] Mở lại form quiz vừa lưu → xác nhận câu hỏi cũ load lại đúng (không phải form trống).
- [ ] Sửa/thêm/xoá câu hỏi → lưu lại → xác nhận cập nhật đúng.

### A.11. Instructor — tạo đề thi Midterm/Final (Module 08)

- [ ] Trong trang sửa khoá học → mục **Exams** → dòng **Final exam** (hoặc Midterm) → **Create**.
- [ ] Điền Title, Time limit, Passing score, Max attempts, Questions per attempt.
- [ ] Thêm câu hỏi vào **ngân hàng câu hỏi** — số câu trong ngân hàng phải **nhiều hơn** "Questions per attempt".
- [ ] Save → bấm lại **Edit** → xác nhận toàn bộ dữ liệu cũ (kể cả đáp án đúng) load lại đúng, không phải form trống.
- [ ] **Sửa đề sau khi đã có sinh viên làm bài** (dùng lại đề ở A.7 sau khi có ít nhất 1 lượt làm) → xác nhận **lưu thành công**, không còn bị chặn; điểm của lượt làm **cũ** không đổi.
- [ ] Bấm **Attempts** ở 1 đề đã có người làm → thấy bảng điểm + cột **"Suspicious activity"** (số lần chuyển tab/thoát fullscreen nếu sinh viên có làm ở A.7).

### A.12. Thảo luận khoá học, AI kiểm duyệt, cảnh báo khẩn cấp realtime (Tuần 3)

Cần `ai-service` đang chạy (xem 0.1). Không có `GROQ_API_KEY` thật thì mọi bài đăng **fail-open** thành APPROVED + không urgent — vẫn test được luồng CRUD/moderate/WebSocket, chỉ không test được **AI phân loại đúng nội dung thật**.

**Đăng bài & bình luận (học viên đã ghi danh):**
- [ ] Vào 1 khoá đã ghi danh → `/learn/{uuid}` → bấm **Discussion** (hoặc vào thẳng `/courses/{uuid}/discussion`) → gõ nội dung → **Post** → bài xuất hiện ngay trong danh sách (AI gọi đồng bộ, không có trạng thái "đang chờ duyệt").
- [ ] Bấm **Comments** dưới 1 bài → gõ bình luận → **Reply** → bình luận xuất hiện ngay, không cần reload.
- [ ] Học viên **không** thấy badge trạng thái (Approved/Rejected) hay nút duyệt — chỉ giảng viên/admin thấy.

**Kiểm duyệt AI + override thủ công (giảng viên sở hữu khoá, hoặc admin):**
- [ ] Vào trang quản lý khoá (`/instructor/courses/{uuid}`) → bấm **Discussion** → thấy đúng badge trạng thái AI đã gán (Approved/Rejected) trên mỗi bài.
- [ ] Bấm **Reject** trên 1 bài đang Approved → badge chuyển Rejected ngay, nút đổi thành **Approve**; học viên khác (chưa phải chủ bài, không phải giảng viên) reload lại danh sách → bài **biến mất** khỏi danh sách của họ (chỉ thấy APPROVED).
- [ ] Bấm **Approve** lại → bài xuất hiện lại cho học viên khác.
- [ ] Đăng nhập bằng 1 giảng viên **khác** (không sở hữu khoá này) → vào thẳng URL discussion của khoá → **không** thấy badge/nút duyệt (không phải chủ khoá, không phải admin).

**Cảnh báo khẩn cấp + WebSocket realtime (cần `GROQ_API_KEY` thật để AI thực sự gắn cờ `urgent` — nếu chỉ test fail-open thì bỏ qua phần "xuất hiện cảnh báo", chỉ test phần kết nối/UI rỗng):**
- [ ] Đăng nhập giảng viên/admin → menu hoặc navbar → **Alerts** (`/instructor/urgency`) → góc phải trên hiện **"Live"** (chấm wifi xanh) nghĩa là WebSocket/STOMP đã kết nối và xác thực JWT thành công — nếu hiện **"Offline"** mãi, kiểm tra token còn hạn và backend đã khởi động lại sau khi build code Tuần 3 (WebSocketConfig không tự nạp lại nếu backend chưa restart).
- [ ] (Cần `GROQ_API_KEY` thật, model `openai/gpt-oss-20b` — xem Mục G) Học viên đăng 1 bài có nội dung thực sự khẩn cấp (theo ngữ cảnh diễn đàn khoá học) → AI gắn `urgent=true` → giảng viên sở hữu khoá đang mở `/instructor/urgency` thấy **banner đỏ xuất hiện ngay** (không cần reload) + toast "Urgent post in ...". Ví dụ nội dung đã verify thật sẽ gắn `urgent=true` (gian lận thi đang diễn ra): *"Em đang thấy 1 bạn trong lớp dùng điện thoại giấu trong tay áo để tra đáp án ngay trong lúc làm bài thi cuối kỳ bây giờ, thầy/cô xử lý giúp em gấp ạ."* — bài than phiền bình thường (ví dụ lỗi âm thanh video) sẽ **không** bị gắn urgent.
- [ ] Bấm **Acknowledge** trên 1 cảnh báo → chuyển sang "Acknowledged by ..." ngay, biến mất khỏi bộ lọc "Only show unacknowledged" (mặc định bật).
- [ ] (Cần đợi đủ `app.urgency.sla-minutes`, mặc định 120 phút — hạ giá trị này trong `application.properties` khi test để không phải chờ lâu) Cảnh báo **chưa acknowledge** quá hạn SLA → job quét mỗi phút (`UrgencyServiceImpl.escalateOverdueAlerts`) tự gửi email escalation cho giảng viên — không có `spring.mail.*` thật thì log backend ghi lỗi gửi mail nhưng job vẫn tiếp tục chạy bình thường cho các bản ghi khác (fail gracefully, xem Mục F).

**Phân quyền (curl, không có trên UI):**
- [ ] Học viên gọi `PATCH /posts/{id}/moderate` → `403 POST_MODERATE_NOT_ALLOWED` (12002).
- [ ] Giảng viên gọi `GET /urgency` của khoá không sở hữu → không thấy cảnh báo của khoá đó (danh sách rỗng hoặc chỉ có của khoá mình, không lỗi).

---

## B. Test qua Postman/API (chỉ Tuần 1)

> Bộ Postman hiện **chỉ cover Tuần 1** (Auth, Course, Video, Enrollment, Cart, Order, Payment) — Module 08 (quiz/exam) và Tuần 2 (wallet/certificate) **chưa có** trong collection, test 2 phần đó qua Mục A hoặc curl thủ công.

### B.1. Reset DB sạch trước khi chạy (khuyến nghị)

Bộ Postman giả định DB sạch — nếu đã có `student1`/`instructor1`/category "Lap trinh" từ trước, các bước Register/Create Category sẽ báo lỗi *đã tồn tại* (không phải bug, chỉ lệch thứ tự regression).

```bash
docker compose down -v   # XOÁ TOÀN BỘ DATA hiện có - cân nhắc trước khi chạy
docker compose up -d
```

### B.2. Import & chạy

1. Postman → **Import** → `postman/Unideas.postman_collection.json` + `postman/Unideas.postman_environment.json`.
2. Chọn environment **"Unideas Local"**.
3. Chạy 3 request Register (Student/Instructor/Admin) trước, promote role bằng SQL (xem 0.2), rồi **Run collection** (Collection Runner) từ "Login" trở đi — theo đúng thứ tự folder 01→08.
4. Tab **Test Results** phải **Pass** hết, kể cả các request tên có "expect 403/400" (pass nghĩa là đúng trả lỗi như tên mô tả).

**Riêng S3 video** (folder 04): sau request "Presign Video Upload", copy `s3PresignedPutUrl` → tạo 1 request `PUT` thủ công (Body → binary → chọn file bất kỳ) → mới chạy tiếp "Complete Video Upload".

**Riêng Stripe webhook thật**: request "Checkout" không tự bắn webhook — dùng Stripe CLI:
```bash
stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe
stripe trigger checkout.session.completed
```

### B.3. Test nhanh Module 08 / Tuần 2 qua curl (không cần Postman)

Ví dụ khung lệnh (thay token/uuid thật):

```bash
# Nộp quiz
curl -X POST http://localhost:8080/api/v1/quiz/<quizId>/attempts \
  -H "Authorization: Bearer <studentToken>" -H "Content-Type: application/json" \
  -d '{"answers":[{"questionId":1,"selectedOptionIndex":0}]}'

# Bắt đầu làm bài thi
curl -X POST http://localhost:8080/api/v1/exams/<examUuid>/start \
  -H "Authorization: Bearer <studentToken>"

# Xin nonce liên kết ví
curl -X POST http://localhost:8080/api/v1/auth/wallet/link/nonce \
  -H "Authorization: Bearer <studentToken>" -H "Content-Type: application/json" \
  -d '{"walletAddress":"0x..."}'

# Tra cứu chứng chỉ công khai (không cần token)
curl "http://localhost:8080/api/v1/certificates/verify?wallet=0x..."
```

---

## C. Đối chiếu kết quả — cái gì là bug, cái gì là "chưa cấu hình"

| Hiện tượng | Là bug? | Ghi chú |
|---|---|---|
| `code:8001 PAYMENT_PROVIDER_ERROR` khi checkout | Không | Chưa set `STRIPE_SECRET_KEY` thật |
| Order kẹt ở `PENDING` mãi dù đã thanh toán thành công trên trang Stripe | Không | `stripe listen` đã bị tắt/chưa chạy — xem 0.4 để kiểm tra và gửi lại webhook, không cần thanh toán lại |
| HTTP 500 khi presign video/ảnh bìa | Không | Chưa set 4 biến AWS |
| Chứng chỉ ở lại `FAILED` mãi | Không (nếu chưa set Web3) | Chưa set `WEB3_RELAYER_PRIVATE_KEY`/`WEB3_CONTRACT_ADDRESS` — xem log backend sẽ ghi rõ; nếu đã set đủ mà vẫn FAILED thì **là bug**, xem log chi tiết |
| `code:3001 Unauthenticated` dù đã có token | **Có thể là bug** | Kiểm tra token còn hạn (30 phút), không dính khoảng trắng khi copy |
| `code:5002/6002/...` (already exists/in cart) ở request đầu tiên | Không | DB chưa reset sạch |
| Anti-skip cho tua tự do dù strict đang BẬT, trên video **chưa từng xem qua giai đoạn tắt strict** | **Có, là bug** | Video cũ từng bị mở khoá vĩnh viễn lúc strict tắt sẽ mãi mãi tua tự do — đây là hành vi **đã biết và đúng theo thiết kế** (xem A.5), chỉ report bug nếu xảy ra trên video MỚI |
| Response thiếu field, sai kiểu dữ liệu, sai HTTP status | **Có** | Báo lại kèm response đầy đủ |

## D. Bảng mã lỗi (ErrorCode) — tra nhanh khi thấy lỗi lạ

| Dải mã | Domain |
|---|---|
| 1000 | Validation chung |
| 2000 | User |
| 3000 | Auth (kể cả wallet: 3003-3007) |
| 4000 | Token |
| 5000 | Course |
| 6000 | Cart |
| 7000 | Order |
| 8000 | Payment |
| 9000 | Certificate |
| 10000 | Urgency |
| 11000 | Quiz/Exam |
| 12000 | Discussion (post/comment) |

| Code | Ý nghĩa | HTTP |
|---|---|---|
| 2002/2003 | Email/Username đã tồn tại | 400 |
| 2004 | Sai mật khẩu | 400 |
| 3001 | Chưa đăng nhập / token sai | 401 |
| 3002 | Đã đăng nhập nhưng không đủ quyền | 403 |
| 3003 | Địa chỉ ví đã liên kết với tài khoản khác | 400 |
| 3004 | Chưa xin nonce trước khi verify liên kết ví | 400 |
| 3005 | Nonce hết hạn (5 phút) | 400 |
| 3006 | Chữ ký không khớp địa chỉ ví | 400 |
| 3007 | Không có tài khoản nào liên kết với ví này (web3 login) | 404 |
| 5003 | Course không tồn tại | 404 |
| 5004 | Không phải chủ course | 403 |
| 5008 | Course không free, phải qua cart | 400 |
| 5010 | Chưa ghi danh | 403 |
| 5011 | Video bị khoá (chưa làm quiz video trước) | 403 |
| 6002 | Course đã có trong giỏ | 400 |
| 8001 | Lỗi từ Stripe | 502 |
| 8002 | Chữ ký webhook không hợp lệ | 400 |
| 9001 | Certificate không tồn tại | 404 |
| 9002 | Chỉ certificate FAILED mới retry được | 400 |
| 11001 | Video chưa có quiz | 404 |
| 11003 | Chưa xem xong video, chưa nộp quiz được | 403 |
| 10001 | Cảnh báo khẩn cấp không tồn tại | 404 |
| 10002 | Không phải giảng viên phụ trách cảnh báo này | 403 |
| 10003 | Cảnh báo đã được acknowledge trước đó | 400 |
| 12001 | Bài viết không tồn tại | 404 |
| 12002 | Chỉ giảng viên chủ khoá hoặc admin mới duyệt được bài | 403 |
| 11004 | Exam không tồn tại | 404 |
| 11008 | Đã có 1 lượt làm exam đang dang dở | 400 |
| 11009 | Đã dùng hết số lượt làm exam | 400 |
| 11011 | Hết giờ làm bài | 400 |

Bảng đầy đủ xem `src/main/java/com/ThanhT/Final_project/exception/ErrorCode.java`.

## E. Test tự động (unit + context load)

```bash
./mvnw test
```
Hiện tại: **134 test** (Mockito, không cần DB thật, trừ 1 test load full Spring context) — cover Auth, Course/Video, Cart/Order/Payment (bao gồm regression cho lỗi giải mã webhook lệch phiên bản API Stripe — xem Mục F), Quiz, Exam (bao gồm ký/verify chữ ký thật bằng web3j), Wallet (ký/verify chữ ký chéo thư viện), Certificate (eligibility, mint, retry), Discussion/Urgency Tuần 3 (moderate/reject, tạo escalation khi urgent, phân quyền list/moderate/acknowledge, quét SLA quá hạn + fail-open khi gửi mail lỗi).

Riêng `ai-service` (Python) có bộ test độc lập, không nằm trong `./mvnw test`:
```bash
cd ai-service && source .venv/bin/activate && pytest tests/ -v
```
8 test, mock hoá lệnh gọi Groq — cover approved/rejected/fail-open/lỗi validate cho `/moderate`, urgent/not-urgent/fail-open/JSON hỏng cho `/detect-urgency`.

CI (`.github/workflows/ci.yml`) chạy lại đúng bộ này + build/test smart contract (Hardhat, mạng local giả lập — không đụng testnet thật) trên mỗi push/PR vào `main`, container Postgres+RabbitMQ sạch. **Đã xác nhận chạy xanh thật trên GitHub** (không chỉ local nữa).

## F. Giới hạn đã biết (không phải bug)

- Metadata chứng chỉ NFT dùng presigned S3 URL có hạn 7 ngày, không phải lưu trữ vĩnh viễn thật sự (production thật cần IPFS/pinning service) — đủ dùng để demo/chấm điểm.
- Ví relayer dùng cho việc mint là ví testnet tạo riêng cho dự án, chứa MATIC/POL **không có giá trị thật** — hết tiền thì nạp thêm qua faucet Polygon Amoy (`faucet.polygon.technology`, chọn mạng Amoy). Chứng chỉ `FAILED` vì hết tiền không cần hoàn thành lại khoá học — chỉ cần nạp thêm rồi gọi `POST /certificates/{uuid}/retry-mint` (token admin).
- `stripe listen` là tiến trình tạm thời, không tự khởi động lại — xem 0.4 để biết cách kiểm tra/khôi phục nếu order bị kẹt PENDING.
- Test video/MetaMask bằng công cụ tự động hoá trình duyệt (không phải người thật) sẽ không phát được video hoặc không mở được popup MetaMask — đây là giới hạn của công cụ, không phải bug của app. Test 2 phần này bắt buộc bằng tay trên trình duyệt thật.
- WebSocket realtime (Tuần 3) dùng `SimpleBroker` nội bộ của Spring (không phải relay qua RabbitMQ/Amazon MQ) — đơn giản và đủ đúng đặc tả cho 1 instance backend chạy local/demo, nhưng **không** hoạt động đúng nếu scale ra nhiều instance backend cùng lúc (mỗi instance có broker riêng, client nối vào instance nào chỉ nhận được cảnh báo do instance đó xử lý). Nâng cấp lên STOMP relay qua broker ngoài nếu triển khai nhiều instance thật ở Tuần 4.
- AI phân loại nội dung thật (moderate/detect-urgency) đã live-test xong với `GROQ_API_KEY` thật trên production (20/09/2026) — cả 4 kịch bản (urgent/không urgent, toxic/không toxic) đều phân loại đúng. Chi tiết bug đã gặp và cách sửa: xem Mục G (đổi model + nâng cấp SDK `groq`).
- `npx eslint .` ở frontend báo 12 lỗi (không phải build/test) — đều là rule React 19 mới về `setState` gọi trong `useEffect` và truy cập `ref.current` lúc render, nằm ở `VideoPlayer.tsx`, `ThemeToggle.tsx`, `QuizPanel.tsx`. Không ảnh hưởng chức năng (đã live-test các trang này chạy đúng), để dành dọn sau nếu có thời gian — không phải việc phải làm trước khi bảo vệ.
- Học viên tự xoá bài thảo luận của chính mình khỏi tầm nhìn nếu bị giảng viên REJECT — `list()` chỉ hiện bài APPROVED cho người không phải chủ khoá/admin, kể cả với chính tác giả bài đó. Là cách thiết kế đơn giản hoá (lọc theo status, không theo "có phải tác giả không"), không phải bug, nhưng nên biết trước khi demo phần discussion để không bị hỏi bất ngờ.

## G. Bug thật đã tìm thấy và sửa qua quá trình test (lịch sử, để tham khảo)

Các bug dưới đây **đã được sửa**, liệt kê lại để hiểu vì sao code hiện tại viết như vậy (tránh vô tình sửa ngược lại khi refactor sau này):

- **Webhook Stripe không cập nhật order** dù nhận được `200 OK` — nguyên nhân: thư viện `stripe-java:29.0.0` không khớp phiên bản API mà tài khoản Stripe đang chạy, khiến hàm giải mã dữ liệu event (`getObject()`) âm thầm trả về rỗng thay vì báo lỗi. Đã sửa bằng cách thêm `deserializeUnsafe()` làm phương án dự phòng (`PaymentServiceImpl.extractSession`) — đây là cơ chế chính thức Stripe khuyến nghị cho đúng tình huống lệch phiên bản này.
- **Mint chứng chỉ báo lỗi "insufficient funds" dù ví relayer còn tiền** — nguyên nhân: `DefaultGasProvider` (giá gas + hạn mức gas cố định, viết sẵn trong SDK) không khớp với mức tối thiểu và chi phí thực tế của mạng Amoy tại thời điểm chạy. Đã sửa bằng cách hỏi trực tiếp mạng để lấy giá gas hiện tại (`web3j.ethGasPrice()`) và ước lượng đúng gas cần dùng cho lệnh mint cụ thể (`web3j.ethEstimateGas()`), thay vì dùng số cố định đoán trước.
- **Bài thi tự nộp/hết hạn ngay sau khi vừa bắt đầu (chỉ xảy ra trên production, không tái hiện được ở local)** — nguyên nhân: `expiresAt` lưu kiểu `LocalDateTime` (không có múi giờ) do backend tính trên server Render chạy múi UTC, nhưng frontend chạy ở trình duyệt Việt Nam (UTC+7) parse chuỗi đó bằng `new Date(...)` lại hiểu nhầm là giờ địa phương của máy client — lệch 7 tiếng khiến hạn thi bị coi là đã qua ngay khi vừa tạo. Đã sửa bằng cách đổi `expiresAt` sang `Instant` (thời điểm tuyệt đối UTC) ở entity/DTO/service, Jackson serialize kèm hậu tố `Z` nên JS parse đúng bất kể múi giờ trình duyệt; kèm migration `V12` chuyển cột DB từ `TIMESTAMP` sang `TIMESTAMPTZ`.
- **AI không gắn `urgent=true` cho bài đăng khẩn cấp thật, `/moderate` không nhận diện nội dung độc hại** — nguyên nhân kép: (1) model `llama-3.3-70b-versatile` cấu hình từ Tuần 3 đã bị Groq ngừng hỗ trợ (`model_not_found`) — đổi sang `openai/gpt-oss-20b` (bản chính thức, không phải Preview); (2) model mới là "reasoning model", tiêu tốn token cho phần suy nghĩ nội bộ (`message.reasoning`) *trước khi* xuất câu trả lời thật vào `message.content` — với `max_tokens=5` cũ của `/moderate`, toàn bộ ngân sách bị suy nghĩ ăn hết, `content` rỗng, service fail-open về "approved" dù nội dung độc hại thật sự. Đã sửa bằng `max_tokens=150` + `reasoning_effort="low"`; đồng thời phải nâng cấp SDK `groq` từ `0.15.0` lên `1.7.0` vì bản cũ chưa hỗ trợ tham số `reasoning_effort` (gọi thẳng vào Groq thật sẽ báo lỗi `TypeError`, không phải lỗi logic).
