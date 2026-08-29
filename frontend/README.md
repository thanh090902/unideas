# Unideas — Frontend

Giao diện web cho nền tảng khoá học Unideas. Next.js App Router + TypeScript (strict) + Tailwind v4, style riêng cho Unideas (không dùng theme mua sẵn) — nền xám-lạnh, điểm nhấn đồng/hổ phách, font Bricolage Grotesque (display) + IBM Plex Sans (body).

## Chạy local

1. Backend phải chạy trước ở `http://localhost:8080/api/v1` (xem README ở thư mục gốc).
2. Cài dependency:
   ```
   npm install
   ```
3. (Tuỳ chọn) tạo `.env.local` nếu backend không chạy ở port mặc định:
   ```
   NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1
   ```
   Không có file này app vẫn chạy được — giá trị trên là default cứng trong `lib/axiosClient.ts`.
4. Chạy dev server:
   ```
   npm run dev
   ```
   Mở `http://localhost:3000`.

## Kiểm tra trước khi nộp bài

```
npx tsc --noEmit   # type-check
npm run build      # production build - bắt lỗi Next.js-specific (vd thiếu Suspense)
```

## Cấu trúc

```
app/                     Route theo App Router (public, auth, cart/checkout, học tập, instructor, admin)
components/               Component dùng chung (Navbar, CourseCard, AuthProvider, CartProvider...)
components/ui/            Primitive tự viết theo phong cách shadcn (Button, Input, Checkbox, RadioGroup...)
lib/api/                  1 file/domain, gọi axios + unwrap ApiResponse<T>
lib/types.ts              Type khớp 1-1 với DTO backend
lib/axiosClient.ts        Axios instance: tự gắn JWT, tự refresh token khi 401, unwrap response
hooks/useRequireRole.ts   Bảo vệ trang theo role (redirect nếu chưa đăng nhập / sai role)
```

## Trạng thái tính năng (khớp API đã build ở backend tính đến hết Tuần 1)

| Vai trò | Đã làm |
|---|---|
| Khách/Student | Trang chủ (tìm kiếm, lọc danh mục, lọc miễn phí), chi tiết khoá học, đăng ký/đăng nhập, giỏ hàng, checkout Stripe, học tập (video player + tiến độ), lịch sử đơn hàng |
| Instructor | Dashboard khoá học của tôi, tạo/sửa khoá học, xuất bản, upload video (presign S3 → PUT → complete) |
| Admin | Quản lý danh mục, xem toàn bộ đơn hàng |

## Giới hạn đã biết (không phải bug)

- **Video/S3**: cần biến môi trường AWS thật ở backend để presign/phát video hoạt động — không có, endpoint trả lỗi rõ ràng thay vì crash. Đã verify thật với S3 bucket thật ở phiên làm việc trước.
- **Checkout/Stripe**: cần `STRIPE_SECRET_KEY` thật ở backend để tạo được Checkout Session — không có, trả lỗi 502 rõ ràng.
- **Đăng ký luôn tạo role STUDENT** (đúng thiết kế backend) — chưa có UI cho Admin tạo tài khoản Instructor (chưa có `UserController`), phải gán role qua SQL khi test (xem `TESTING.md` ở thư mục gốc).
- **Chưa test được responsive mobile bằng browser automation** trong phiên này (công cụ resize không đổi được viewport thật) — code dùng class Tailwind mobile-first chuẩn (`sm:`/`md:`/`lg:`) nên về lý thuyết đúng, nhưng nên tự kiểm tra lại bằng DevTools trước khi nộp.
