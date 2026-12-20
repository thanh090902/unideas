# Kế hoạch về đích — CHUYỂN SANG PROJECT CHÍNH (từ 20/12 chiều)

> Thầy: đủ chức năng cho 7+, quan trọng là TRẢ LỜI ĐƯỢC CÂU HỎI (bối cảnh → bài toán → vì sao chọn công nghệ → giới hạn).
> Revise_Beginning dừng ở Day 6A (đủ để đã hiểu code Day 1–6A). Từ giờ chạy + test + ôn trực tiếp trên project chính.
> Web3/NFT: gác lại.

## 6 luồng chính để ăn điểm
| # | Luồng | Đã ôn ở revise | Cần thêm |
|---|---|---|---|
| 1 | JWT + phân quyền + OAuth2 Google/GitHub | Day 1 | **OAuth2 (chưa ôn)** |
| 2 | Khoá học + S3 presigned | 2A | bản đồ FE |
| 3 | Chống tua + quiz + strict | 3A | bản đồ FE |
| 4 | Exam chống gian lận | 3B, 5C | bản đồ FE |
| 5 | Stripe + webhook + RabbitMQ | 2B | bản đồ FE, chạy thật với stripe listen |
| 6 | AI kiểm duyệt + khẩn cấp + WebSocket | 5A, 5B, 6A | bản đồ FE |

## Giai đoạn 1 — Chạy project chính thật (theo TESTING.md mục 0)
- [ ] docker compose (Postgres 5432, RabbitMQ 5672) — tắt stack của revise nếu đang chạy (cùng cổng 8080)
- [ ] Bổ sung .env.local (project chính) còn thiếu: GROQ (ai-service), OAUTH2_GITHUB_*, OAUTH2_GOOGLE_*, RESEND_API_KEY (tuỳ), STRIPE_WEBHOOK_SECRET từ `stripe listen`
- [ ] Web3 (tuỳ): thay WEB3_RELAYER_PRIVATE_KEY + WEB3_CONTRACT_ADDRESS bằng ví/contract MỚI của revise (ví cũ đã lộ key)
- [ ] Chạy: backend (source .env.local), ai-service (uvicorn :8000), frontend (npm run dev :3000), stripe listen
- [ ] Tạo admin đầu tiên (TESTING.md 0.2)

## Giai đoạn 2 — Test A–Z theo TESTING.md mục A (ghi lại bug / chỗ "chưa cấu hình")
A.1 auth · A.3 instructor tạo khoá · A.4 mua + học · A.5 chống tua · A.6 quiz · A.7 exam · A.10–A.11 tạo quiz/đề · A.12 thảo luận + AI + khẩn cấp · A.9 admin

## Giai đoạn 3 — Ôn trên code project chính
- [ ] OAuth2 (Day 6) — ôn sâu
- [ ] Day 7 bản đồ nhanh: đánh giá sao, thống kê admin + PDF, khoá tài khoản, sửa hồ sơ, ảnh thảo luận
- [ ] Bản đồ FE cho 6 luồng: trang → component → hàm lib/api → endpoint
- [ ] notes/Defense_Playbook.md: mỗi luồng 1 trang (bối cảnh · phương án & lý do · demo · FE · JSON · BE · giới hạn · câu hỏi)

## Giai đoạn 4 — Tổng duyệt
- [ ] Dữ liệu demo sẵn (admin, giảng viên, 2 học viên, khoá có video/quiz/exam)
- [ ] Kịch bản demo 30 phút
- [ ] Hỏi đáp thử
