# Day 2C — Admin tạo Instructor/Admin account

> Commit gốc: `d4df4d7` (Add UserController: admin creates Instructor/Admin accounts via API).
> Package: `src/main/java/com/ThanhT/Final_project/`.

## 1. Vấn đề cần giải quyết

Từ đầu đồ án, muốn có tài khoản INSTRUCTOR/ADMIN để test phải chạy tay `UPDATE users SET role = ...`
trực tiếp trên DB — không demo được cho giáo viên (không có UI/API thật). Day 2C thay thế hoàn toàn
bước đó bằng 3 endpoint thật.

## 2. 3 endpoint mới

📂 `controller/UserController.java` (`@RequestMapping("/users")`) · `service/implementation/UserServiceImpl.java` · `dto/request/UserCreateRequest.java`

| Endpoint | Quyền | Dùng để |
|---|---|---|
| `GET /users?role=&page=&size=` | `@PreAuthorize ROLE_ADMIN` | Trang admin quản lý người dùng, lọc theo role, phân trang (tái dùng `PageResponse` có sẵn) |
| `POST /users` | `@PreAuthorize ROLE_ADMIN` | Admin tạo trực tiếp 1 tài khoản INSTRUCTOR/ADMIN (không qua email verify) |
| `GET /users/instructors` | Public (thêm vào `PUBLIC_GET` trong `SecurityConfig`) | Trang khoá học hiển thị danh sách giảng viên |

### `POST /users` — vì sao chặn role STUDENT
`UserCreateRequest` có field `role` bắt buộc; `UserServiceImpl.create()` **từ chối ngay nếu
`role == STUDENT`** → `ErrorCode.USER_ROLE_NOT_ALLOWED (2005)`. Lý do: STUDENT đã có đường tự đăng ký
công khai `/auth/register` (Day 1) — API này **chỉ dành cho việc admin cấp tài khoản nội bộ**
(giảng viên, admin khác), không phải cổng đăng ký thứ hai cho học viên.

Check thứ tự: role hợp lệ → email chưa tồn tại (`EMAIL_ALREADY_EXISTS`) → username chưa tồn tại
(`USERNAME_ALREADY_EXISTS`) → mã hoá password bằng `passwordEncoder.encode()` (Argon2, giống
`AuthenticationServiceImpl.register()`) → lưu. `active` giữ mặc định `true` ở `UserEntity` —
app này đã bỏ cổng xác thực email (commit `3d5a819`), nên tài khoản admin tạo cũng active ngay,
nhất quán với self-register.

### `GET /users/instructors` — vì sao public
Trang liệt kê khoá học cần hiển thị tên giảng viên cho khách chưa đăng nhập xem được — giống
`GET /courses` cũng public. Trả `List<UserResponse>` sắp theo tên (`findByRoleOrderByFullNameAsc`),
không phân trang vì số giảng viên thường nhỏ.

## 3. Thay đổi file có sẵn

- **`UserRepository`**: thêm `findByRole(UserRole, Pageable)` (cho `GET /users` lọc + phân trang) và
  `findByRoleOrderByFullNameAsc(UserRole)` (cho danh sách giảng viên).
- **`SecurityConfig`**: thêm `"/users/instructors"` vào mảng `PUBLIC_GET`.
- **`ErrorCode`**: thêm `USER_ROLE_NOT_ALLOWED(2005)` — đúng dải số domain user (2000) đã quy ước.
- `UserMapper`/`UserResponse`/`PageResponse` **đã có sẵn từ Day 1**, không đổi.

## 4. Test (`UserServiceImplTest`, 5 case)

- `create` role STUDENT → `USER_ROLE_NOT_ALLOWED`, không gọi `save`.
- `create` email trùng → `EMAIL_ALREADY_EXISTS`, không gọi `save`.
- `create` hợp lệ (INSTRUCTOR) → password được hash trước khi lưu, role đúng.
- `listInstructors` → chỉ trả role INSTRUCTOR.
- `list` có `role` → gọi `findByRole`, **không** gọi `findAll` (đúng nhánh if/else).

## 5. Câu trả lời ngắn khi bảo vệ

- **Vì sao không cho tạo STUDENT qua API này?** — STUDENT đã tự đăng ký được qua `/auth/register`
  công khai; API này chỉ để admin cấp quyền nội bộ, nếu cho tạo STUDENT luôn sẽ thành 2 cổng đăng ký
  trùng chức năng, không rõ nên dùng cái nào.
- **`/users/instructors` public thì có lộ gì không?** — Chỉ trả tên/role công khai qua `UserMapper`
  (không có password/email nhạy cảm tuỳ theo `UserResponse` định nghĩa), mục đích hiển thị y như
  `GET /courses`.
- **Sao không validate password mạnh hơn (ký tự đặc biệt...)?** — Ngoài phạm vi Day 2C, giữ
  `@Size(min = 8)` nhất quán với mức validate hiện có ở `/auth/register`.
