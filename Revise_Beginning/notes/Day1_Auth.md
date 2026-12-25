# Day 1 — Auth core (commit `47797b5`)

> Ghi chú tổng ôn để bảo vệ đồ án. Mỗi mục có ghi file liên quan để mở code ra đối chiếu.
> Package gốc: `src/main/java/com/ThanhT/Final_project/`

## Mục lục
1. [Tổng quan endpoint](#1-tổng-quan-endpoint)
2. [Access token vs Refresh token](#2-access-token-vs-refresh-token)
3. [Filter chain — request đi qua những đâu](#3-filter-chain--request-đi-qua-những-đâu)
4. [JwtAuthFilter, Principal, Authorities](#4-jwtauthfilter-principal-authorities)
5. [Flow: JWT hợp lệ / không hợp lệ](#5-flow-jwt-hợp-lệ--không-hợp-lệ)
6. [401 vs 403 — ai bắt, ở đâu](#6-401-vs-403--ai-bắt-ở-đâu)
7. [Register / Login / Argon2](#7-register--login--argon2)
8. [Refresh (rotate) / Logout](#8-refresh-rotate--logout)
9. [Xử lý lỗi & format response](#9-xử-lý-lỗi--format-response)
10. [Entity & DB](#10-entity--db)
11. [App khởi động thế nào](#11-app-khởi-động-thế-nào)
12. [Điểm yếu / hướng cải tiến](#12-điểm-yếu--hướng-cải-tiến)
13. [Câu trả lời ngắn khi bảo vệ](#13-câu-trả-lời-ngắn-khi-bảo-vệ)
14. [Test](#14-test)
15. [Hạ tầng repo](#15-hạ-tầng-repo)
16. [Checklist trước khi commit](#16-checklist-trước-khi-commit)

---

## 1. Tổng quan endpoint

Mọi URL có tiền tố `/api/v1` (do `server.servlet.context-path`).

| Method | URL | Public? | Service method |
|---|---|---|---|
| POST | `/auth/register` | ✅ | `register()` |
| POST | `/auth/login` | ✅ | `login()` |
| POST | `/auth/refresh` | ✅ | `refresh()` |
| POST | `/auth/logout` | ❌ cần access token | `logout()` |
| GET | `/auth/me` | ❌ cần access token | `introspect()` |

📂 `controller/AuthenticationController.java`, `config/SecurityConfig.java` (mảng `PUBLIC`)

`PUBLIC` viết `/auth/login` nhưng URL thật là `/api/v1/auth/login` → vẫn khớp vì Spring Security so khớp đường dẫn **bên trong app** (đã bỏ context-path). `ApiResponse.path` lấy `getRequestURI()` nên vẫn hiện đủ `/api/v1/...`.

---

## 2. Access token vs Refresh token

| | Access token | Refresh token |
|---|---|---|
| Dạng | JWT có chữ ký (`sub`, `username`, `role`, `iat`, `exp`) | UUID ngẫu nhiên |
| Thời hạn | 30 phút (`app.jwt.access-token-ttl-minutes`) | 7 ngày (`REFRESH_TOKEN_TTL_DAYS`) |
| Server lưu? | **Không** — chỉ verify chữ ký bằng secret | **Có** — bảng `refresh_tokens` |
| Dùng để | Gọi mọi API (`Authorization: Bearer ...`) | Chỉ để xin cặp token mới |
| Thu hồi? | Không, chờ hết hạn | Có (`revoked = true`) |

**Ý tưởng:** access token nhanh (không query DB) nhưng không thu hồi được → cho sống ngắn. Refresh token kiểm soát được (nằm DB) → cho sống dài.

📂 `config/JwtService.java`, `entities/auth/RefreshTokenEntity.java`

---

## 3. Filter chain — request đi qua những đâu

```
Request
  │
JwtAuthFilter                 → token hợp lệ: gắn user vào SecurityContext; lỗi: để trống
AnonymousAuthenticationFilter → context trống thì gắn user "anonymous"
ExceptionTranslationFilter    → bọc try/catch các filter phía sau, đổi exception thành 401/403
AuthorizationFilter           → kiểm tra luật permitAll / authenticated: cho qua hoặc ném AccessDeniedException
  │
DispatcherServlet → Controller → Service
```

**Mỗi filter làm đúng 1 việc:**
- `JwtAuthFilter`: user là ai?
- `AnonymousAuthenticationFilter`: không biết là ai → coi là khách
- `AuthorizationFilter`: khách/user này có được vào URL này không?
- `ExceptionTranslationFilter`: bị từ chối thì 401 hay 403?

### AuthorizationFilter nằm ở đâu?
Không có class nào tên vậy trong code. Spring **tự tạo** khi gọi:
```java
http.authorizeHttpRequests(auth -> auth
        .requestMatchers(PUBLIC).permitAll()
        .anyRequest().authenticated());
```
Lambda bên trong là **bộ luật**. Luật so từ trên xuống, khớp luật nào trước thì dùng luật đó; `anyRequest()` bắt buộc đứng cuối.

- `AuthorizationFilter` **không** gắn anonymous, **không** tự viết response → nó chỉ **ném** `AccessDeniedException`.
- Phân công trong đồ án: `AuthorizationFilter` lo "đã đăng nhập chưa", `@PreAuthorize` (từ Day 2+) lo "đúng role chưa".

### `addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)`
- `UsernamePasswordAuthenticationFilter` = filter login bằng form + session của Spring. Đồ án **không bật** `formLogin()` nên filter này **không chạy**.
- Ở đây nó chỉ là **mốc vị trí**: đặt `JwtAuthFilter` vào chỗ filter login thường đứng → chạy sớm, kịp gắn authentication trước bước kiểm tra quyền.

### Xem tận mắt thứ tự filter
```properties
logging.level.org.springframework.security=TRACE
```
(nhớ xoá sau khi ôn)

---

## 4. JwtAuthFilter, Principal, Authorities

📂 `config/JwtAuthFilter.java`, `config/CustomUserPrincipal.java`

```java
String header = request.getHeader("Authorization");
if (header == null || !header.startsWith("Bearer ")) { filterChain.doFilter(...); return; }
String token = header.substring(7);
try {
    Claims claims = jwtService.extractAllClaims(token);
    List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
    CustomUserPrincipal principal = new CustomUserPrincipal(username, authorities);
    var auth = new UsernamePasswordAuthenticationToken(principal, null, authorities);
    SecurityContextHolder.getContext().setAuthentication(auth);
} catch (JwtException | IllegalArgumentException ignored) {
    SecurityContextHolder.clearContext();
}
filterChain.doFilter(request, response);
```

### Principal = "ai", Authorities = "được làm gì"
- **Principal** (`CustomUserPrincipal implements UserDetails`): chỉ giữ `username` + quyền, tạo từ JWT → **không query DB** mỗi request (stateless). `getPassword()` trả `null`; `isEnabled()`... trả `true`.
- **Authorities**: danh sách `GrantedAuthority`, thực chất là chuỗi, vd `ROLE_STUDENT`.
  - `hasRole("ADMIN")` tự thêm `ROLE_` → tìm `ROLE_ADMIN`
  - `hasAuthority("ROLE_ADMIN")` so nguyên chuỗi
- **Authentication** = cái "vỏ" gồm principal + credentials + authorities + cờ `authenticated`.

### Vì sao truyền authorities 2 lần (vào principal và vào token)?
1. Spring kiểm tra quyền bằng `authentication.getAuthorities()`, **không** đọc từ principal — vì `getPrincipal()` có kiểu `Object` (có thể là String, Jwt, UserDetails...).
2. Constructor **3 tham số** mới set `authenticated = true`. Bản 2 tham số → `authenticated = false`.
3. Không thể tạo bản 2 tham số rồi `setAuthenticated(true)` — Spring ném `IllegalArgumentException` (cố ý).

Có thể viết gọn: `new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())`.

### Nếu lỡ dùng bản 2 tham số với token hợp lệ?
`AuthorizationFilter` thấy `isAuthenticated() == false` → chặn. `ExceptionTranslationFilter` thấy user **không phải anonymous** (là `UsernamePasswordAuthenticationToken`) → `AccessDeniedHandler` → **403**. Controller không chạy. (Đã kiểm tra trên Spring Security 7.0.2.)

| Tình huống | Authentication | AuthorizationFilter | Kết quả |
|---|---|---|---|
| Token đúng, 3 tham số | user, authenticated=true | cho qua | 200 |
| Token đúng, 2 tham số | user, authenticated=false | chặn, không anonymous | **403** |
| Không token | anonymous | chặn, anonymous | 401 |

### Vì sao filter KHÔNG tự trả 401?
- Nếu trả 401 rồi `return` thì `AuthorizationFilter` không bao giờ chạy → **endpoint public cũng bị chặn**. Vd: access token hết hạn còn nằm trong header khi gọi `/auth/refresh` → user kẹt, không refresh được.
- Filter **không biết** endpoint nào public (chỉ `AuthorizationFilter` biết) → muốn tự trả 401 phải chép `PUBLIC` sang → 2 nơi phải sửa.
- 401 chỉ được tạo ở 1 chỗ (`AuthenticationEntryPoint`) → format thống nhất.
- Lưu ý: filter **có bắt** exception (`catch`) nhưng **không trả** response lỗi.

---

## 5. Flow: JWT hợp lệ / không hợp lệ

📂 `config/JwtService.java` — `extractAllClaims()`:
```java
Jwts.parser().verifyWith(getKey()).build()
    .parseSignedClaims(token)   // kiểm tra định dạng + chữ ký + exp cùng lúc
    .getPayload();
```
Không cần tự viết `if (exp < now)` — jjwt tự ném exception.

### Hợp lệ (10:10, token exp 10:30) → `GET /auth/me`
```
JwtAuthFilter: parse OK → gắn user (authenticated=true)
AuthorizationFilter: authenticated() → cho qua
Controller → introspect(): lấy principal → findByUsername → UserResponse
→ 200
```

### Hết hạn (10:45, token exp 10:30) → `GET /auth/me`
```
JwtAuthFilter: ExpiredJwtException → catch → clearContext → VẪN doFilter
AnonymousAuthenticationFilter: gắn anonymous
AuthorizationFilter: cần authenticated, là anonymous → AccessDeniedException
ExceptionTranslationFilter: anonymous → AuthenticationEntryPoint
→ 401 { code: 3001, message: "Unauthenticated" }   (controller không chạy)
```

### Các kiểu token lỗi khác — cùng đường, cùng 401
| Tình huống | Exception |
|---|---|
| Hết hạn | `ExpiredJwtException` |
| Sửa payload (vd đổi role → ADMIN) | `SignatureException` (chữ ký không khớp) |
| Ký bằng secret khác | `SignatureException` |
| Chuỗi rác | `MalformedJwtException` |
| `"Bearer "` rỗng | `IllegalArgumentException` |
| Không có header | không parse, `return` sớm |

→ Không ai giả role được vì muốn sửa payload phải ký lại, mà ký lại cần `APP_JWT_SECRET`.

### Endpoint public với token hết hạn (`/auth/refresh`)
Filter xoá context → `permitAll` cho qua dù anonymous → controller kiểm tra **refresh token** trong body.

### Vòng đời phía frontend
```
gọi API → 401 → /auth/refresh → nhận token mới → gọi lại API
```

---

## 6. 401 vs 403 — ai bắt, ở đâu

| | 401 Unauthorized | 403 Forbidden |
|---|---|---|
| Nghĩa | Chưa xác thực ("bạn là ai?") | Đã xác thực nhưng không đủ quyền |
| Client làm gì | Refresh / login lại | Báo không có quyền |
| ErrorCode | `UNAUTHENTICATED` 3001 | `FORBIDDEN` 3002 |

Không được gộp: frontend dựa vào đó để quyết định refresh hay báo lỗi quyền.

```
┌──────── TẦNG FILTER (Spring Security) ────────┐
│ AuthorizationFilter từ chối → ExceptionTranslationFilter
│    ├─ anonymous → AuthenticationEntryPoint → 401   ①
│    └─ đã login  → AccessDeniedHandler     → 403   ④
└───────────────────────────────────────────────┘
┌──────── TẦNG CONTROLLER / SERVICE (Spring MVC) ┐
│ @PreAuthorize từ chối   → GlobalExceptionHandler.handleAccessDenied → 403  ③
│ throw AppException(...) → GlobalExceptionHandler.handleAppException → 401/... ②
└───────────────────────────────────────────────┘
```

| # | Status | Ở đâu | Ví dụ | Ai trả response |
|---|---|---|---|---|
| ① | 401 | Filter | Không token gọi `/auth/me` | `AuthenticationEntryPoint` (SecurityConfig) |
| ② | 401 | Service | Refresh token đã revoked | `GlobalExceptionHandler.handleAppException` |
| ③ | 403 | `@PreAuthorize` | STUDENT gọi API của INSTRUCTOR | `GlobalExceptionHandler.handleAccessDenied` |
| ④ | 403 | Filter (luật theo URL) | Hiện không dùng | `AccessDeniedHandler` mặc định (không theo format ApiResponse) |

- `@RestControllerAdvice` chỉ hoạt động trong Spring MVC → **không** bắt được lỗi ở tầng filter.
- Vì sao phải tự viết `AuthenticationEntryPoint`: không bật formLogin/httpBasic → entry point mặc định là `Http403ForbiddenEntryPoint` → chưa đăng nhập cũng bị 403. Ghi đè để trả đúng 401 + format `ApiResponse`.
- Nếu có luật theo URL (④) → nên thêm `exceptionHandling(h -> h.accessDeniedHandler(...))` để format thống nhất.

---

## 7. Register / Login / Argon2

📂 `dto/request/RegisterRequest.java`, `LoginRequest.java`, `service/implementation/AuthenticationServiceImpl.java`

### Register
```
PUBLIC → cho qua
Controller: @Valid RegisterRequest
   email @Email @NotBlank | username @NotBlank @Size(4–50) | password @NotBlank @Size(min 8) | fullName @NotBlank
   sai → MethodArgumentNotValidException → handleValidation → 400 / 1001 (service KHÔNG chạy)
Service register() @Transactional:
   existsByEmail    → EMAIL_ALREADY_EXISTS 2002
   existsByUsername → USERNAME_ALREADY_EXISTS 2003
   passwordHash = passwordEncoder.encode(password)   // Argon2
   role = STUDENT (gán cứng)
   save → @PrePersist sinh uuid, createdAt
userMapper.toResponse → UserResponse (không có passwordHash)
→ 200
```
- Validation ở controller (dữ liệu sai), service lo luật nghiệp vụ cần DB.
- `handleValidation` chỉ trả **lỗi đầu tiên** (`getFieldError()`).
- Role gán cứng: nếu lấy từ request, ai cũng tự đăng ký làm ADMIN được.
- Trả DTO chứ không trả entity: mapper quyết định field nào lộ ra.

### Login
```
findByUsername → USER_NOT_FOUND 2001 (404)
passwordEncoder.matches(raw, hash) → sai → WRONG_PASSWORD 2004 (400)
lastLoginAt = now
generateAccessToken + createRefreshToken
→ 200 { accessToken, refreshToken }
```

### Argon2
- `encode()` sinh **salt ngẫu nhiên** mỗi lần → 2 user cùng mật khẩu có hash khác nhau. Salt + tham số lưu ngay trong chuỗi hash (`$argon2id$v=19$m=...$salt$hash`).
- Dùng `matches()` chứ không `encode(raw).equals(hash)` — vì encode mỗi lần ra salt mới, không bao giờ bằng. `matches()` lấy salt từ hash cũ để băm lại rồi so.
- Argon2 cố tình **chậm + tốn RAM** → brute-force đắt. MD5/SHA-256 thiết kế để **nhanh** → không hợp cho mật khẩu.

---

## 8. Refresh (rotate) / Logout

📂 `AuthenticationServiceImpl` (`refresh`, `logout`, `createRefreshToken`, `getValidRefreshToken`), `ErrorCode` (4001–4004)

### Tạo (lúc login/refresh)
```java
token      = UUID.randomUUID()
expiryDate = now + 7 ngày
revoked    = false
→ save (thêm 1 dòng mới vào refresh_tokens)
```

### Refresh hợp lệ
```
POST /auth/refresh { refreshToken: "#1" }  (public)
getValidRefreshToken:
   không có trong DB → INVALID_REFRESH_TOKEN 4001
   revoked           → REFRESH_REVOKED       4004
   quá hạn           → REFRESH_TOKEN_EXPIRED 4002
oldToken.setRevoked(true)
→ trả access mới + refresh "#2" (dòng mới)
```

| id | token | revoked |
|---|---|---|
| 1 | #1 | true ← đã dùng |
| 2 | #2 | false ← mới |

- **Rotate**: mỗi refresh token chỉ dùng **1 lần** → token cũ bị lộ thì đã vô dụng.
- **Dirty checking**: `setRevoked(true)` không cần `save()` — entity lấy ra trong `@Transactional` được JPA theo dõi, lúc commit tự sinh `UPDATE`. Bỏ `@Transactional` thì thay đổi không được lưu.
- Lỗi refresh đi qua `GlobalExceptionHandler` (tầng service), khác với 401 của access token (tầng filter).

### Logout
```
POST /auth/logout { refreshToken } + cần access token còn hạn (không public)
không tìm thấy → REFRESH_TOKEN_NOT_FOUND 4003
setRevoked(true)
```
- Access token **vẫn dùng được** tới khi hết hạn (≤ 30 phút) — logout chỉ chặn xin token mới.

### Vòng đời
```
login → access(30') + refresh#1
   → access hết hạn → 401 → refresh(#1) → access mới + refresh#2 (#1 revoked)
   → ... → logout(#n) → phải login lại
```

---

## 9. Xử lý lỗi & format response

📂 `exception/AppException.java`, `ErrorCode.java`, `GlobalExceptionHandler.java`, `dto/ApiResponse.java`

```
Service: throw new AppException(ErrorCode.XXX)
   ↓
@RestControllerAdvice GlobalExceptionHandler
   ├─ AppException                    → handleAppException → status + code từ ErrorCode
   ├─ MethodArgumentNotValidException → handleValidation   → 400 / 1001
   ├─ AccessDeniedException           → handleAccessDenied → 403 / 3002
   └─ Exception                       → handleUnknown      → 500 / 9999
```
- `ErrorCode` gom: mã số (dải theo domain) + message + HTTP status.
  - 1000 validation · 2000 user · 3000 auth · 4000 token · 5000 course · 6000 cart · 7000 order · 8000 payment · 9000 certificate · 10000 urgency
- `AppException extends RuntimeException` → unchecked, `@Transactional` tự rollback.
- Spring chọn handler **cụ thể nhất** → `AccessDeniedException` vào `handleAccessDenied`, không vào `handleUnknown`.
- `ApiResponse`: `@JsonInclude(NON_NULL)` → field null không xuất hiện; `code` mặc định 1000 = thành công.

```json
{ "code": 1000, "result": { ... }, "message": "Login successfully",
  "path": "/api/v1/auth/login", "traceId": "None", "timestamp": 1765380000000 }
```

---

## 10. Entity & DB

📂 `entities/auth/UserEntity.java`, `RefreshTokenEntity.java`, `repositories/auth/*`, `resources/db/migration/V1__init.sql`

- **Flyway tạo bảng**, Hibernate chỉ **validate** (`ddl-auto=validate`) → lệch thì app không khởi động.
  - Không dùng `ddl-auto=update`: không có lịch sử, có thể phá dữ liệu.
  - Không sửa migration cũ: Flyway lưu checksum trong `flyway_schema_history` → sửa là lỗi. Sai thì viết migration mới.
- **2 loại ID**: `id` (Long, `IDENTITY` ↔ `BIGSERIAL`) dùng nội bộ / JOIN / FK; `uuid` công khai trả ra API → không lộ ID tuần tự, không đoán được.
- `@PrePersist`: tự sinh `uuid`, `createdAt` trước INSERT. `updatable = false` → không bao giờ bị UPDATE.
- `@Enumerated(EnumType.STRING)`: lưu `"STUDENT"` thay vì số thứ tự → chèn thêm giá trị vào enum không làm sai dữ liệu cũ.
- Giá trị mặc định Java: `active = true`, `avatarUrl = "/files/default/avatar.png"`.
- `RefreshTokenEntity.user`: `@ManyToOne(fetch = LAZY)` — 1 user nhiều refresh token.
- Spring Data **derived query**: `findByUsername`, `existsByEmail` → tự sinh SQL từ tên method; trả `Optional` để buộc xử lý không tìm thấy.
- Nhỏ: `email`, `username` đã `UNIQUE` (Postgres tự tạo index) → `idx_users_email`, `idx_users_username` là index thừa.

---

## 11. App khởi động thế nào

📂 `FinalProjectApplication.java`, `config/FlywayMigrationListener.java`, `resources/META-INF/spring.factories`, `resources/application.properties`, `config/OpenApiConfig.java`

```
1. SpringApplication.run
2. Đọc application.properties + biến môi trường
3. ApplicationPreparedEvent → FlywayMigrationListener.migrate()   ← tạo/cập nhật bảng
4. Tạo bean: DataSource, EntityManagerFactory (Hibernate validate), SecurityFilterChain, controller/service/repo
5. Tomcat mở cổng 8080, phục vụ /api/v1/...
```

### FlywayMigrationListener + spring.factories
- `pom.xml` chỉ có `flyway-core` + `flyway-database-postgresql` → không có gì tự chạy migration (theo comment: Boot 4 tách auto-config Flyway khỏi core) → tự chạy bằng listener.
- Chọn `ApplicationPreparedEvent`: sau khi đọc config, **trước** khi tạo bean → migration xong trước khi Hibernate validate.
- Đăng ký qua `spring.factories` (không dùng `@Component`): lúc event này Spring **chưa quét** component; `spring.factories` đọc từ đầu → áp dụng cho cả `main()` lẫn `@SpringBootTest`.
- ⚠️ `spring.flyway.enabled` / `spring.flyway.locations` trong properties **không có tác dụng** với cách này (listener tự đặt location).
- ⚠️ Cần tự kiểm tra lại: thêm starter Flyway của Spring Boot 4 có cho lại auto-config không.

### application.properties
| Dòng | Ý nghĩa |
|---|---|
| `server.servlet.context-path=/api/v1` | Tiền tố mọi URL |
| `${DB_HOST:localhost}` | Đọc biến môi trường, có default cho dev |
| `ddl-auto=validate` | Hibernate chỉ so, không sửa DB |
| `open-in-view=false` | Kết nối DB không giữ suốt request → mọi truy cập DB phải trong service `@Transactional`, map sang DTO trước khi trả |
| `app.jwt.secret=${APP_JWT_SECRET:dev-only...}` | Secret thật qua biến môi trường |

### `open-in-view=false` — ví dụ cụ thể

**LAZY là gì:** `RefreshTokenEntity.user` là `@ManyToOne(fetch = LAZY)`. `findByToken(...)` chỉ chạy `SELECT * FROM refresh_tokens ...`; field `user` là **proxy** (chỉ biết `user_id`). Khi gọi `token.getUser().getUsername()` Hibernate mới chạy `SELECT * FROM users WHERE id = ?` → **cần session DB còn mở**. `open-in-view` quyết định session mở tới lúc nào.

**Ví dụ 1 — code hiện tại, đúng:** trong `refresh()` (`@Transactional`), `oldToken.getUser()` rồi `generateAccessToken(user)` gọi `getUsername()` → SQL 2 chạy khi session còn mở. Ra khỏi service chỉ là `AuthResponse` (DTO). Bật/tắt OSIV đều chạy.

**Ví dụ 2 — viết sai, chạm LAZY ở controller:**
```java
@Transactional
public RefreshTokenEntity findToken(String token) { ... }   // session đóng khi return

// controller, không @Transactional
String username = service.findToken(token).getUser().getUsername();
```
- `open-in-view=false` (đồ án): `LazyInitializationException: could not initialize proxy - no Session` → 500 → phát hiện và sửa ngay (đọc username trong service, trả DTO).
- `open-in-view=true` (mặc định): "chạy được" vì session giữ tới khi trả JSON → query ngầm ở controller, che giấu lỗi thiết kế.

**Ví dụ 3 — N+1:** danh sách 100 token, mỗi token gọi `getUser().getUsername()`
- OSIV bật: chạy êm nhưng DB nhận **1 + 100 = 101** câu SQL → chậm dần khi dữ liệu tăng, không báo lỗi.
- OSIV tắt: nổ lỗi ngay → buộc viết 1 query trong repository:
```java
@Query("SELECT t FROM RefreshTokenEntity t JOIN FETCH t.user")
List<RefreshTokenEntity> findAllWithUser();
```

**Ví dụ 4 — giữ kết nối lâu:** HikariCP mặc định **10 kết nối**. Day 2 có upload S3 / gọi Stripe (vài giây).
- OSIV bật: mỗi request giữ 1 kết nối suốt lúc chờ S3/Stripe → 10 user upload cùng lúc là hết pool, request thứ 11 (kể cả `/auth/login`) phải đứng chờ.
- OSIV tắt: kết nối chỉ giữ trong lúc `@Transactional` chạy (vài ms).
- Khi để mặc định, Spring Boot in cảnh báo `spring.jpa.open-in-view is enabled by default...` lúc khởi động.

| | `open-in-view=true` (mặc định) | `open-in-view=false` (đồ án) |
|---|---|---|
| Truy cập LAZY ở controller | Chạy được, query ngầm | `LazyInitializationException` |
| N+1 | Bị che giấu | Lộ ra ngay |
| Kết nối DB | Giữ suốt request | Chỉ trong `@Transactional` |
| Quy tắc kéo theo | — | Service đọc đủ dữ liệu rồi trả **DTO** |

> Bảo vệ: *"Em tắt open-in-view để session DB chỉ mở trong service @Transactional — truy vấn nằm hết ở tầng service, N+1 hay LAZY sai chỗ báo lỗi ngay thay vì âm thầm làm chậm, và kết nối DB không bị giữ khi chờ dịch vụ chậm như S3/Stripe."*

### `@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)`
Không exclude → Boot tự tạo 1 user in-memory + in mật khẩu ngẫu nhiên ra log. App dùng JWT nên không cần.

### OpenApiConfig
Khai báo Bearer JWT → Swagger (`/api/v1/swagger-ui.html`) có nút **Authorize**, dán token 1 lần là gửi kèm mọi request. Ổ khoá hiện trên cả `/auth/login` chỉ là hiển thị tài liệu, không ảnh hưởng `permitAll`.

---

## 12. Điểm yếu / hướng cải tiến

Nên **chủ động nêu** khi bảo vệ thay vì để bị hỏi.

**Login / Register**
1. **User enumeration**: sai username → 404, sai mật khẩu → 400 → đoán được username tồn tại. Sửa: 1 lỗi chung "Invalid username or password", 401.
2. **Đăng ký trùng đồng thời**: 2 request cùng qua `existsByUsername` → DB `UNIQUE` ném `DataIntegrityViolationException` → rơi vào `handleUnknown` → **500**. Sửa: bắt riêng exception này → trả 2002/2003.
3. **`handleUnknown` trả `ex.getMessage()`** → có thể lộ câu SQL / tên constraint. Sửa: trả message chung, chi tiết chỉ ghi log.
4. **Chưa kiểm tra `active`** ở `login()` / `refresh()` (sẽ làm ở Day 7 — suspend).
5. `handleValidation` chỉ trả 1 lỗi field.

**Token**
6. Không phân biệt access token hết hạn vs token giả (cùng 401/3001) → có thể thêm mã riêng cho "expired".
7. Không thu hồi được access token (giới hạn của JWT stateless) → giữ TTL ngắn.
8. **Chưa có reuse detection**: refresh token đã revoked bị gửi lại = dấu hiệu bị đánh cắp → nên revoke toàn bộ token của user.
9. Refresh token lưu **dạng thô** trong DB → nên lưu hash (SHA-256).
10. **Race condition** khi 2 request refresh cùng token → dùng `@Lock(PESSIMISTIC_WRITE)` hoặc `@Version`.
11. Dòng refresh token cũ không bao giờ bị xoá → job `@Scheduled` dọn dẹp.

**Khác**
12. Index thừa trên `email`, `username`.
13. `spring.flyway.*` trong properties không được dùng.

---

## 13. Câu trả lời ngắn khi bảo vệ

- **UsernamePasswordAuthenticationFilter?** — Filter login form + session của Spring; đồ án không bật formLogin nên nó không chạy, chỉ dùng làm mốc để đặt JwtAuthFilter chạy trước bước kiểm tra quyền.
- **Vì sao truyền authorities vào token?** — Spring kiểm tra quyền bằng `Authentication.getAuthorities()` (principal kiểu Object), và constructor 3 tham số mới set authenticated = true.
- **Vì sao filter không tự trả 401?** — Filter chỉ xác định user là ai; chặn do AuthorizationFilter, trả 401 do AuthenticationEntryPoint. Filter tự trả 401 thì endpoint public như /auth/refresh cũng bị chặn khi header còn token hết hạn.
- **401 vs 403?** — 401 chưa xác thực, 403 đã xác thực nhưng thiếu quyền. Lỗi tầng filter do Spring Security bắt (AuthenticationEntryPoint → 401); lỗi tầng controller/service do GlobalExceptionHandler bắt.
- **Server lưu access token ở đâu?** — Không lưu. Chỉ cần secret để verify chữ ký và đọc exp → stateless.
- **Access vs refresh?** — Access là JWT stateless 30 phút, không query DB. Refresh là UUID lưu DB 7 ngày, có rotate (dùng 1 lần, token cũ bị revoke) → thu hồi được phiên và giảm thiệt hại khi lộ.
- **Vì sao Argon2?** — Có salt ngẫu nhiên, cố tình chậm + tốn RAM → chống brute-force; MD5/SHA-256 quá nhanh.
- **Flyway?** — Schema quản lý bằng migration có version; Hibernate chỉ validate. Tự chạy qua FlywayMigrationListener ở ApplicationPreparedEvent (trước khi tạo bean), đăng ký bằng spring.factories để áp dụng cả main lẫn test.
- **open-in-view=false?** — Session DB chỉ mở trong service @Transactional → N+1 / LAZY sai chỗ lộ lỗi ngay, không giữ kết nối khi chờ S3/Stripe; service luôn trả DTO.
- **id vs uuid?** — id Long làm khoá chính nội bộ (JOIN nhanh), uuid công khai trả ra API để không lộ ID tuần tự.

---

## 14. Test

📂 `src/test/java/com/ThanhT/Final_project/service/AuthenticationServiceImplTest.java`, `FinalProjectApplicationTests.java`
Chạy: `./mvnw test`

### 14.1 Unit test với Mockito — `AuthenticationServiceImplTest`

```java
@ExtendWith(MockitoExtension.class)
class AuthenticationServiceImplTest {
    @Mock PasswordEncoder passwordEncoder;
    @Mock UserRepository userRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock UserMapper userMapper;
    @Mock JwtService jwtService;
    @InjectMocks AuthenticationServiceImpl authenticationService;
```
- **Không có Spring, không có DB** → chạy rất nhanh, chỉ test **logic của service**.
- `@Mock`: object giả, mặc định trả `null` / `false` / `Optional.empty()`... cho tới khi được "dạy".
- `@InjectMocks`: Mockito tự `new AuthenticationServiceImpl(...)` và đưa 5 mock vào qua constructor (nhờ `@RequiredArgsConstructor`). Đây là lợi ích của constructor injection — dễ test.

**Mẫu 3 bước (Arrange – Act – Assert):**
```java
// Arrange: dạy mock
when(userRepository.existsByEmail(...)).thenReturn(false);
when(passwordEncoder.encode("password123")).thenReturn("hashed");
when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0)); // save trả lại chính entity truyền vào

// Act: gọi method cần test
UserResponse response = authenticationService.register(request);

// Assert: kiểm tra kết quả + kiểm tra tương tác
assertThat(response.role()).isEqualTo(UserRole.STUDENT);
verify(userRepository).save(argThat(u -> u.getPasswordHash().equals("hashed") && u.getRole() == UserRole.STUDENT));
```
- `verify(...save(argThat(...)))`: kiểm tra **cái gì được lưu** → chứng minh mật khẩu đã được hash và role bị gán cứng STUDENT.
- `verify(userRepository, never()).save(any())`: email trùng thì **không được lưu**.
- `assertThatThrownBy(...).isInstanceOf(AppException.class)` + so `getErrorCode()` → kiểm tra **đúng mã lỗi**, không chỉ "có lỗi".

**7 test hiện có:**
| Test | Kiểm tra |
|---|---|
| `register_savesStudentWithHashedPassword_...` | lưu user với hash + role STUDENT |
| `register_throws_whenEmailAlreadyExists` | `EMAIL_ALREADY_EXISTS`, không save |
| `login_returnsTokenPair_whenPasswordMatches` | trả access + refresh token |
| `login_throwsWrongPassword_...` | `WRONG_PASSWORD` |
| `refresh_revokesOldTokenAndIssuesNewPair_...` | token cũ `revoked = true`, có access mới |
| `refresh_throwsRefreshRevoked_...` | `REFRESH_REVOKED` |
| `refresh_throwsExpired_...` | `REFRESH_TOKEN_EXPIRED` |

**Điểm hay bị hỏi:**
- Tên test theo dạng `method_kếtQuả_whenĐiềuKiện` → đọc tên là biết test gì.
- `MockitoExtension` dùng **strict stubs**: stub mà không được dùng tới → test fail (`UnnecessaryStubbingException`) → giữ test gọn, đúng.
- Test `refresh_throwsRefreshRevoked` không set `expiryDate` (null) mà vẫn chạy vì `getValidRefreshToken` kiểm tra `revoked` **trước** `expiryDate`. Đổi thứ tự 2 `if` là test này nổ `NullPointerException`.
- Test refresh chỉ kiểm tra `oldToken.isRevoked()` trên **object Java**. Vì không có DB nên **không chứng minh được** dirty checking thật sự sinh câu `UPDATE` → việc đó là của integration test.

**Chưa được test (lỗ hổng coverage):**
- `USERNAME_ALREADY_EXISTS`, `USER_NOT_FOUND`, `INVALID_REFRESH_TOKEN`
- `logout()`, `introspect()`
- `JwtService` (tạo / parse token), `JwtAuthFilter`, `SecurityConfig` (chưa có test MockMvc cho 401 / 403 / public)

### 14.2 `FinalProjectApplicationTests.contextLoads()`
```java
@SpringBootTest
class FinalProjectApplicationTests { @Test void contextLoads() {} }
```
- Không có code trong test nhưng **khởi động toàn bộ app** → kiểm tra: Flyway chạy được migration, Hibernate validate entity khớp bảng, mọi bean inject được, SecurityConfig hợp lệ. Lỗi ở đâu là test fail.
- Cần **Postgres thật** (do `FlywayMigrationListener` + `ddl-auto=validate`) → local cần `docker compose up`, CI có service container.
- `pom.xml` đã có Testcontainers (`junit-jupiter`, `postgresql`) nhưng **chưa dùng** → hướng cải tiến: dùng Testcontainers để test tự bật Postgres, không phụ thuộc DB bên ngoài.

### 14.3 Unit test vs integration test
| | Unit (Mockito) | Integration (`@SpringBootTest` / Testcontainers) |
|---|---|---|
| Spring / DB | Không | Có |
| Tốc độ | Rất nhanh | Chậm hơn |
| Chứng minh | Logic nghiệp vụ, đúng mã lỗi | Các phần ghép với nhau chạy thật (SQL, transaction, security) |

---

## 15. Hạ tầng repo

### 15.1 `docker-compose.yml` — môi trường chạy local
- `postgres:16-alpine` (DB `unideas`, user/pass `unideas`), có `healthcheck` (`pg_isready`), `volume` → **dữ liệu còn sau khi tắt container**.
- `rabbitmq:3.13-management-alpine` + UI quản lý (guest/guest).
- Cổng đã đổi để **không đụng project chính**: Postgres `5434:5432`, RabbitMQ `5673:5672`, UI `15673`.
- ⚠️ **Không khớp với `application.properties`**: default là `DB_PORT:5432`, `RABBITMQ_PORT:5672`, trong khi README ghi "không cần set biến môi trường". Chạy `./mvnw spring-boot:run` không set gì → app kết nối cổng **5432** (có thể là Postgres của project chính, hoặc lỗi kết nối). Cần chạy kèm `DB_PORT=5434 RABBITMQ_PORT=5673`, hoặc sửa default.

### 15.2 `.github/workflows/ci.yml` — GitHub Actions
```
Kích hoạt: push / pull request vào main
Service containers: postgres:16-alpine (5432), rabbitmq:3.13-alpine (5672), có health check
Bước:
  1. Checkout
  2. Cài JDK 21 (temurin) + cache Maven
  3. ./mvnw -B -ntp compile
  4. ./mvnw -B -ntp test    (set DB_*, RABBITMQ_*, APP_JWT_SECRET=ci-only-...)
  5. ./mvnw -B -ntp package -DskipTests   (chỉ trên main)
```
- `-B` = batch mode (không hỏi tương tác), `-ntp` = không in tiến trình tải → log gọn.
- `package -DskipTests` vì test **vừa chạy ở bước 4**, không chạy lại.
- Secret CI là giá trị riêng cho CI, không phải secret production.
- CI xanh là điều kiện bắt buộc trước khi merge (theo CLAUDE.md).
- Đã kiểm tra: `ci.yml` trong `Revise_Beginning` giống hệt bản trong commit `47797b5`.

### 15.3 `pom.xml` — dependency đáng chú ý
| Dependency | Vì sao |
|---|---|
| `spring-boot-starter-security` | Filter chain, PasswordEncoder... |
| `bcprov-jdk18on` (Bouncy Castle) | `Argon2PasswordEncoder` cần thư viện này để băm Argon2 |
| `jjwt-api` / `jjwt-impl` / `jjwt-jackson` | Tạo và parse JWT (api để code gọi, impl + jackson cần lúc chạy) |
| `spring-boot-starter-data-jpa` + `postgresql` | JPA / Hibernate + driver Postgres |
| `flyway-core` + `flyway-database-postgresql` | Migration (chạy tay qua listener) |
| `spring-boot-starter-validation` | `@Valid`, `@NotBlank`, `@Email`... |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI |
| `lombok` | `@Getter`, `@RequiredArgsConstructor`, `@Builder`... |
| `spring-boot-starter-test`, `spring-security-test`, Testcontainers | Test |
| `starter-mail`, `starter-amqp`, `stripe-java`, `commons-lang3` | **Đã khai báo sẵn nhưng Day 1 chưa dùng** (cho các Day sau) |

---

## 16. Checklist trước khi commit

- [x] Ôn xong mục 1–15
- [ ] `docker compose up -d` rồi chạy test với đúng cổng: `DB_PORT=5434 RABBITMQ_PORT=5673 ./mvnw test`
- [ ] 7 unit test + `contextLoads` xanh
- [ ] Commit
