# Unideas — Mục lục ôn tập bảo vệ đồ án

> File này chỉ là **mục lục + lịch trình**. Nội dung chi tiết từng ngày nằm ở
> `notes/DayN_*.md` — mỗi ngày 1 file riêng (để không bị phình 1 file khổng lồ).
> **Phần Day-1 chi tiết trước đây viết trực tiếp ở đây đã bị xoá vì sai** (nhầm
> login tra theo email + trả 401 chung — thực tế code tra theo `username`, lỗi
> tách riêng `USER_NOT_FOUND` 404 / `WRONG_PASSWORD` 400). Bản đúng, đã verify
> lại với code thật, nằm ở `notes/Day1_Auth.md`.

## Danh sách note theo ngày

| Day | File | Trạng thái |
|---|---|---|
| 1 | [`notes/Day1_Auth.md`](notes/Day1_Auth.md) | ✅ Đã có, đã verify khớp code |
| 2A | [`notes/Day2A_CourseCatalog.md`](notes/Day2A_CourseCatalog.md) | ✅ Đã commit (`f077cf2`), đã test local S3 với bucket mới |
| 2B | [`notes/Day2B_Cart_Order_Stripe.md`](notes/Day2B_Cart_Order_Stripe.md) (tóm tắt) + [`notes/Day2B_Review.md`](notes/Day2B_Review.md) (ôn chi tiết) | ✅ Đã commit, đã test (V3 migration áp dụng, DB có đủ 5 bảng mới) |
| 2C | [`notes/Day2C_Admin_Users.md`](notes/Day2C_Admin_Users.md) (tóm tắt) + [`notes/Day2C_Review.md`](notes/Day2C_Review.md) (ôn chi tiết) | ✅ Đã commit |
| — | Frontend (`625eca7`, `5996587`) + Postman (`3ff4086`) | ⏳ Dồn lại chép 1 lần cuối, sau khi xong hết backend |
| 3A | [`notes/Day3A_Quiz_AntiSkip.md`](notes/Day3A_Quiz_AntiSkip.md) (tóm tắt) + [`notes/Day3A_Review.md`](notes/Day3A_Review.md) (ôn chi tiết) | ✅ Đã commit |
| 3B | [`notes/Day3B_Exam.md`](notes/Day3B_Exam.md) (tóm tắt) + [`notes/Day3B_Review.md`](notes/Day3B_Review.md) (ôn chi tiết) | ✅ Đã commit |
| 4A | [`notes/Day4A_Contract.md`](notes/Day4A_Contract.md) (tóm tắt) + [`notes/Day4A_Review.md`](notes/Day4A_Review.md) (ôn chi tiết) + [`notes/Web3_Basics.md`](notes/Web3_Basics.md) (nền tảng Web3) | ✅ Đã commit |
| 4B | [`notes/Day4B_Wallet.md`](notes/Day4B_Wallet.md) | ✅ Đã implement + test + thử thật end-to-end (Postman + MetaMask), **đang staged chờ bạn review** |
| 4C | [`notes/Day4C_CertificateMint.md`](notes/Day4C_CertificateMint.md) | ✅ Đã commit |
| 5A | [`notes/Day5A_Discussion_AI.md`](notes/Day5A_Discussion_AI.md) | ✅ Đã commit (`81ea7bc`) |
| 5B | [`notes/Day5B_Urgency_Realtime.md`](notes/Day5B_Urgency_Realtime.md) | ✅ Đã commit (`5cd0276`) |
| 5C | [`notes/Day5C_5D.md`](notes/Day5C_5D.md) (mục 1) | ✅ Đã commit (`2a8d154`) |
| 5D | [`notes/Day5C_5D.md`](notes/Day5C_5D.md) (mục 2) | ✅ Đã commit (`ea528d6`) |
| 6A | [`notes/Day6A_Notifications_Cheer.md`](notes/Day6A_Notifications_Cheer.md) | ✅ Đã implement + test (183/183), backend only |
| 6B | `notes/Day6B_EmailVerify_OAuth2.md` | ⏳ Chưa viết (email verification V17 + OAuth2 V18) |
| 7 | `notes/Day7_Rating_Suspend_Profile.md` | ⏳ Chưa viết |

## Lịch trình (đã chia nhỏ Day 2 theo đúng commit thật trên `main`)

| Day | Nội dung | Commit |
|---|---|---|
| **1** | Auth core: Register/Login/JWT/Refresh, SecurityConfig (401 vs 403), Argon2 | `47797b5` |
| **2A** | Course catalog (category/course/video), S3 presigned upload, free enrollment, `/courses/mine`, fix lộ exception message | `6c8a459` `b8b6f0a` `e44dfd6` |
| **2B** | Cart, Order checkout, Stripe webhook + fix webhook bỏ sót event | `8eaf465` `9798ad8` |
| **2C** | Admin tạo Instructor/Admin account | `d4df4d7` |
| *(cuối)* | Frontend Next.js đầy đủ + Postman regression suite — chép 1 lần sau khi backend xong hết | `625eca7` `5996587` `3ff4086` |
| **3A** | Lecture quiz, chống tua video (anti-skip), sửa/xoá video, thumbnail S3 | `93f5976` |
| **3B** | Exam engine (timed, anti-cheat) + fix nạp ngân hàng câu hỏi + bump CI | `7ddc9bf` `607c517` `d32b7af` |
| **4A** | NFT certificate smart contract (ERC-721 soulbound, Hardhat + test, deploy Amoy testnet) | `82abce2` |
| **4B** | Wallet linking + Web3 login (SIWE: nonce + ecrecover) | `902585b` |
| **4C** | Certificate minting tự động khi hoàn thành khoá học (backend gọi mint qua contract Day 4A) | `e67455e` |
| **5A** | Thảo luận khoá học (post/comment) + AI kiểm duyệt nội dung (FastAPI + Groq, fail-open) | `3f56b8a` (một phần) + fix `2801cb2` `06b73e8` |
| **5B** | Phát hiện khẩn cấp (UrgencyEscalation) + realtime WebSocket/STOMP + SLA job + email | `3f56b8a` (phần còn lại), pull-forward 1 dòng `@Transactional` từ `b465fd7` (xem note) |
| **5C** | Fix exam attempt hết hạn ngay do lệch múi giờ server/browser (`LocalDateTime` → `Instant`) | `df1ced7` |
| **5D** | Reactions 6 emoji, reply 1 cấp, badge giảng viên/admin, realtime `/topic/course.{uuid}.discussion`, enrollment check cho discussion — backend only | `2eef548` (phần backend) |
| **6A** | Thông báo (chuông) + instructor cheer broadcast — backend only, giữ nguyên enrollment check của 5D (khác bản gốc, xem note) | `d785abf` (phần notifications + cheer) |
| **6B** | Email verification (bắt buộc khi đăng ký) + OAuth2 login (GitHub/Google) | `d785abf` (phần còn lại) |
| **6** | Notifications, email verification (`active` flag), **OAuth2 login** (exchange-code flow), branded email template | `d785abf` `b465fd7` |
| **7** | Course rating + admin stats dashboard, user suspend, self-service profile edit (phụ thuộc `active` ở Day 6), discussion image + comment count | `36b375b` `5a9aa05` `10e8268` |

**Lý do chia nhỏ Day 2:** bảng cũ gộp 8 commit thật (gồm cả toàn bộ frontend) vào 1 "Day 2" —
quá nhiều so với nhịp Day 1 (chỉ 1 commit), dễ lặp lại vấn đề "quá nhiều file" đã gặp trước đó.
`b8b6f0a`/`e44dfd6` đã kiểm tra kỹ: chỉ đụng file course-related, không giao nhau với
`8eaf465`/`3ff4086` (cart/order/Postman) nên cherry-pick tách riêng không bị conflict.

## Hạ tầng local — lưu ý quan trọng (đã sửa trong README, nhắc lại ở đây)

`docker-compose.yml` của `Revise_Beginning` dùng cổng **5434** (Postgres) / **5673** (RabbitMQ)
— đổi khỏi mặc định 5432/5672 để không đụng project chính. `application.properties` **vẫn giữ**
default 5432/5672 (khớp production) nên **luôn phải chạy kèm env var**:
```
DB_PORT=5434 RABBITMQ_PORT=5673 ./mvnw test
DB_PORT=5434 RABBITMQ_PORT=5673 ./mvnw spring-boot:run
```
Quên 2 biến này → app/test cố nối vào cổng 5432/5672, có thể đụng Postgres của project chính.
