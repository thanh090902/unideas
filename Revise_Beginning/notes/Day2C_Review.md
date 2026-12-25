# Day 2C — Admin tạo tài khoản Instructor / Admin (ôn chi tiết)

> Commit gốc: `d4df4d7`. Bản tóm tắt ngắn: `Day2C_Admin_Users.md`.
> 📂 `controller/UserController.java` (`/users`) · `service/implementation/UserServiceImpl.java` · `dto/request/UserCreateRequest.java` · `repositories/auth/UserRepository.java` · `SecurityConfig` · `ErrorCode` (2005).

## Bối cảnh
Day 1: `POST /auth/register` **luôn gán STUDENT** (chống leo quyền). Vậy Instructor/Admin từ đâu ra? → **admin tạo tay** ở Day 2C.
**Mỗi loại tài khoản có đúng 1 cửa vào:** Student → `/auth/register` (công khai) · Instructor/Admin → `POST /users` (chỉ admin).

## Flow 1 — Admin tạo tài khoản `POST /users`
- **Màn hình:** `/admin/users`, khung "Create Instructor / Admin account" (Full name, Email, Username, **Temporary password**, role Instructor/Admin) → nút Create account. FE chỉ cho chọn `"INSTRUCTOR" | "ADMIN"`.
- **Request:** `{ fullName, email, username, password, role: "INSTRUCTOR" }` + token admin.
- **Controller:** `@PreAuthorize` ADMIN; `@Valid UserCreateRequest` = `RegisterRequest` của Day 1 + `@NotNull UserRole role`.
- **Service 3 phần:**
  1. `role == STUDENT` → 400/2005 "use /auth/register for STUDENT accounts" (backend tự chặn dù FE đã ẩn).
  2. Trùng email / username → 2002 / 2003 (y hệt `register()`).
  3. Tạo user: Argon2 `encode` như Day 1; **khác đúng 1 dòng**: `setRole(request.role())` thay vì gán cứng STUDENT. An toàn vì endpoint đã khoá ADMIN.
- **DB:** `users` +1 (`nam_gv`, INSTRUCTOR, `$argon2id$…`). Thầy Nam đăng nhập `/auth/login` bình thường → token `role = INSTRUCTOR` → tạo khoá học được (Day 2A).
- Bị chặn: không phải admin → 403 · role STUDENT → 400/2005 · trùng → 2002/2003 · mật khẩu < 8, email sai → 400/1001.

## Flow 2 — Admin xem danh sách user `GET /users?role&page&size`
- **Màn hình:** bảng ở `/admin/users`, lọc All / Student / Instructor / Admin.
- `@PreAuthorize` ADMIN. Service: có `role` → `findByRole(role, pageable)`, không → `findAll(pageable)`; sắp `createdAt DESC`; `PageResponse`. Cùng khuôn `adminList` đơn hàng (Day 2B).
- Trả `UserResponse` (DTO của Day 1 `/auth/me`): `uuid, email, username, fullName, avatarUrl, role, createdAt, lastLoginAt` — **không có `passwordHash`**.

## Flow 3 — Danh sách giảng viên `GET /users/instructors` (public)
- **Ai dùng:** `/admin/courses` (đổ ô lọc giảng viên khi admin tìm khoá học).
- `SecurityConfig`: thêm `"/users/instructors"` vào **`PUBLIC_GET`** → không cần token.
- Service: `findByRoleOrderByFullNameAsc(INSTRUCTOR)` → `WHERE role = ? ORDER BY full_name ASC`.
- ⚠️ **Lỗ hổng chính của Day 2C:** public nhưng trả `UserResponse` đầy đủ → ai cũng lấy được **email, username, lastLoginAt** của mọi giảng viên. Người dùng duy nhất trên FE lại là trang admin.
  - Sửa: giới hạn ADMIN (bỏ khỏi `PUBLIC_GET` + `@PreAuthorize`), **hoặc** DTO riêng chỉ `uuid + fullName`.
  - Nguyên tắc: mỗi endpoint trả đúng những gì cần (như Day 2A tách Summary / Detail).

## Điểm yếu khác
- Mật khẩu tạm **không bắt buộc đổi** ở lần đăng nhập đầu → admin biết mật khẩu giảng viên mãi.
- `?role=ABC` → không chuyển được enum → 500 (như `?status=ABC` Day 2B).
- Kiểm tra trùng + băm mật khẩu **chép lại** từ `AuthenticationServiceImpl.register()` → nên gom hàm chung.
- FE `usersApi` còn `update`, `suspend`, `unsuspend`, `updateMe` → tính năng Day 7, Day 2C chưa có backend.

## Tóm tắt
| Flow | Màn hình | Request | Quyền | DB |
|---|---|---|---|---|
| 1 Tạo user | Admin / Users — Create Instructor / Admin | `POST /users` | ADMIN | `users` +1 |
| 2 Danh sách user | Admin / Users — bảng + lọc role | `GET /users?role&page&size` | ADMIN | đọc |
| 3 Danh sách giảng viên | Admin / Courses — lọc giảng viên | `GET /users/instructors` | **public** ⚠️ | đọc |

## Câu trả lời khi bảo vệ
> *"Đăng ký công khai luôn là Student để chống leo quyền. Tài khoản Instructor/Admin chỉ admin tạo qua /users, có chặn không cho tạo Student ở cửa này — mỗi loại tài khoản một cửa vào. Role lấy từ request an toàn vì endpoint chỉ admin gọi được. Endpoint danh sách giảng viên hiện public và trả cả email — em xác định đây là điểm cần sửa: giới hạn cho admin hoặc dùng DTO chỉ có tên."*
