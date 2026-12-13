# Day 2A — Course catalog, S3 video, free enrollment

> Commit gốc: `6c8a459` + `b8b6f0a` (`/courses/mine`) + `e44dfd6` (không lộ exception message).
> Package: `src/main/java/com/ThanhT/Final_project/` · Migration: `V2__course_catalog.sql`

## Mục lục
1. [Dữ liệu (V2)](#1-dữ-liệu-v2)
2. [Security & config thay đổi](#2-security--config-thay-đổi)
3. [S3 & presigned URL](#3-s3--presigned-url)
4. [Flow khoá học — CourseServiceImpl](#4-flow-khoá-học--courseserviceimpl)
5. [Upload & xem video — code flow](#5-upload-video--xem-video--coursevideoserviceimpl-code-flow)
6. [Ghi danh & tiến độ](#6-ghi-danh--tiến-độ) · [6b. Category](#6b-category)
7. [Test](#7-test) *(chưa ôn)*

---

## 1. Dữ liệu (V2)
5 bảng: `categories`, `courses`, `course_videos`, `enrollments`, `video_progress`.
- `UNIQUE (user_id, course_id)` trên `enrollments` → 1 học viên ghi danh 1 khoá đúng 1 lần (chặn ở DB kể cả khi 2 request đồng thời).
- `UNIQUE (enrollment_id, video_id)` trên `video_progress` → mỗi lượt ghi danh có đúng 1 dòng tiến độ cho mỗi video.
- `courses.slug` UNIQUE, `courses.status` mặc định `DRAFT`, `price NUMERIC(10,2)`, `currency VARCHAR(3)`.
- `course_videos.upload_status` mặc định `PENDING`, `s3_key` lưu key trên S3 (DB không lưu file).

---

## 2. Security & config thay đổi

### 2.1 `SecurityConfig` — `PUBLIC_GET`
```java
private static final String[] PUBLIC_GET = { "/courses", "/courses/*", "/categories" };
.requestMatchers(HttpMethod.GET, PUBLIC_GET).permitAll()
```
- Khách **xem** được danh mục & khoá học; POST/PATCH thì không (luật chỉ áp dụng `HttpMethod.GET`).
- `*` = đúng 1 đoạn path; `**` = mọi thứ bên dưới → `GET /courses/{uuid}/videos` (2 đoạn) **không** public.

| Endpoint | Tầng filter | `@PreAuthorize` |
|---|---|---|
| `GET /courses`, `GET /courses/{uuid}` | public | — |
| `GET /courses/mine` | **public** (khớp `/courses/*`) | `ROLE_INSTRUCTOR` |
| `POST /courses`, `PATCH /courses/{uuid}`, `PATCH .../publish` | cần đăng nhập | `ROLE_INSTRUCTOR` |
| `GET /categories` | public | — |
| `POST /categories` | cần đăng nhập | `ROLE_ADMIN` |
| `POST .../videos/presign`, `PATCH .../videos/{id}/complete` | cần đăng nhập | `ROLE_INSTRUCTOR` |
| `GET /courses/{uuid}/videos` | cần đăng nhập | — (service tự kiểm tra) |
| `POST .../videos/{id}/progress` | cần đăng nhập | `ROLE_STUDENT` |
| `POST /courses/{uuid}/enroll`, `GET /enrollments/mine` | cần đăng nhập | `ROLE_STUDENT` |

⚠️ **Nghi vấn cần kiểm chứng bằng Postman:** `GET /courses/mine` không token → qua filter (public) → `@PreAuthorize` từ chối trong Spring MVC → `handleAccessDenied` → **403 thay vì 401**. Sửa: khai báo `/courses/mine` là `authenticated()` **trước** luật `PUBLIC_GET`, hoặc tách route `/instructor/courses`.

### 2.2 `@PreAuthorize` lần đầu được dùng
- Chạy nhờ `@EnableMethodSecurity` (có từ Day 1). Bị từ chối → `handleAccessDenied` → 403.
- **Chỉ kiểm tra role**, không biết "khoá học có phải của mình không" → kiểm tra sở hữu nằm trong service (`requireOwnedCourse`) để chống **IDOR** (instructor A sửa khoá của B).

### 2.3 `CurrentUserProvider`
```java
public UserEntity getCurrentUser()               // khách → UNAUTHENTICATED (401 qua handleAppException)
public Optional<UserEntity> getCurrentUserOptional() // khách → Optional.empty()
```
- Gom logic "lấy user hiện tại" vào 1 chỗ (trước nằm trong `introspect()`).
- **Vì sao query lại DB** (khác "stateless" của Day 1?): filter vẫn không query; service query khi cần vì (1) cần `UserEntity` thật để gắn quan hệ JPA (`course.setInstructor(...)`), (2) dữ liệu trong token có thể cũ → chỉ tin `username`.
- `getCurrentUserOptional()` dùng cho endpoint **public** nhưng hành vi đổi theo người gọi (vd chủ khoá xem được khoá DRAFT).

### 2.4 `GlobalExceptionHandler.handleUnknown` (commit `e44dfd6`)
- Không còn trả `ex.getMessage()` → client chỉ thấy `9999 Uncategorized error`; server `log.error("...", ex)` ghi đủ stack trace.
- Bối cảnh: lỗi AWS credentials chain có message mô tả hạ tầng → lộ thông tin. (Sửa đúng điểm yếu #3 trong `Day1_Auth.md` mục 12.)

### 2.5 Config S3 — 4 chỗ
1. **`pom.xml`**: AWS SDK v2 BOM `2.29.52` (`<scope>import</scope>`) + dependency `software.amazon.awssdk:s3` (không ghi version, BOM quản lý; có sẵn `S3Presigner`).
2. **`application.properties`**:
   ```properties
   app.aws.region=${AWS_REGION:ap-southeast-1}
   app.aws.s3.bucket=${AWS_S3_BUCKET:unideas-dev}
   app.aws.s3.presign-put-ttl-minutes=${AWS_S3_PRESIGN_PUT_TTL_MINUTES:15}
   app.aws.s3.presign-get-ttl-minutes=${AWS_S3_PRESIGN_GET_TTL_MINUTES:60}
   ```
   Không có access key — `AWS_ACCESS_KEY_ID`/`AWS_SECRET_ACCESS_KEY` là biến môi trường chuẩn, SDK tự đọc.
3. **`config/S3Config.java`**: `@Bean S3Presigner` chỉ set region; credentials lấy theo **default credentials provider chain**: env var → `~/.aws/credentials` → IAM role (App Runner).
4. **`CourseVideoServiceImpl`**: inject `S3Presigner`; `bucket`, TTL qua `@Value` + **`@NonFinal`** (vì `@FieldDefaults(makeFinal = true)` + `@RequiredArgsConstructor` sẽ đưa mọi field `final` vào constructor → Spring đi tìm bean `String`/`long` → lỗi).

---

## 3. S3 & presigned URL

### 3.1 S3 là gì
Amazon Simple Storage Service = **lưu file trên mạng cho chương trình** (như Google Drive nhưng qua API).

| Khái niệm | Nghĩa | Đồ án |
|---|---|---|
| Bucket | "Kho" chứa file, tên duy nhất toàn cầu | `unideas-dev` |
| Object | 1 file | video bài giảng |
| Key | Tên file, trông như đường dẫn (S3 **không có thư mục thật**) | `courses/{courseUuid}/videos/{videoId}` |
| Region | Trung tâm dữ liệu | `ap-southeast-1` (Singapore) |

**Không lưu video vào DB / ổ server vì:** DB phình to, backup chậm; ổ đĩa của App Runner/Render là tạm, deploy lại mất file, nhiều server không chia sẻ được. → **DB lưu key (`s3_key`), file nằm S3.**

Bucket **private**: gõ thẳng URL → `403 AccessDenied`.

### 3.2 `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`
- Cặp "username + mật khẩu" **cho chương trình**, thuộc 1 **IAM user**.
- `ACCESS_KEY_ID` (vd `AKIA...`) công khai, xuất hiện trong URL. `SECRET_ACCESS_KEY` dùng để **ký**, **không bao giờ** gửi qua mạng.
- Quyền tối thiểu (least privilege):
  ```json
  { "Effect": "Allow", "Action": ["s3:PutObject", "s3:GetObject"],
    "Resource": "arn:aws:s3:::unideas-dev/courses/*" }
  ```
- Bot quét GitHub tìm key bị commit nhầm → giữ ngoài code; production dùng **IAM role** (không có key cố định).

### 3.3 Presigned URL
Ví dụ đời thường: **giấy uỷ quyền có chữ ký + hạn**: "cho người cầm giấy lấy hộp 42 trước 17h".
Backend = người ký · browser = người cầm giấy · S3 = kho so chữ ký.

```
https://unideas-dev.s3.ap-southeast-1.amazonaws.com/courses/7f3c.../videos/42
  ?X-Amz-Algorithm=AWS4-HMAC-SHA256
  &X-Amz-Credential=AKIA.../20261211/ap-southeast-1/s3/aws4_request
  &X-Amz-Date=20261211T160000Z
  &X-Amz-Expires=900
  &X-Amz-SignedHeaders=host
  &X-Amz-Signature=3b1f9c0a7e...
```
| Phần | Nghĩa |
|---|---|
| host + path | bucket, region, **key** |
| `X-Amz-Credential` | Access Key ID + ngày + region → ai ký |
| `X-Amz-Date` / `X-Amz-Expires` | lúc ký / hiệu lực (900s = 15') |
| `X-Amz-Signature` | chữ ký = HMAC(secret, method + bucket + key + thời gian + …) |

- S3 tự tính lại chữ ký bằng bản secret AWS giữ → khớp + chưa hết hạn → cho phép. Sửa bất kỳ ký tự → sai chữ ký.
- **Secret không nằm trong URL**, chỉ có kết quả ký.
- **Ký URL không gọi mạng** (tính toán SigV4 tại chỗ) → app khởi động được khi chưa có credentials; presigner không kiểm tra bucket tồn tại.

### 3.4 Link upload vs link xem
| | Upload | Xem |
|---|---|---|
| Method (nằm trong chữ ký) | **PUT** | **GET** |
| Code | `presignPut(key)` | `presignGet(key)` |
| Hạn | 15 phút | 60 phút |
| Cấp cho | chủ khoá (`requireOwnedCourse`) | đã ghi danh / chủ khoá (`requireEnrolledOrOwner`) |
| Endpoint | `POST /courses/{uuid}/videos/presign` | `GET /courses/{uuid}/videos` |

**Upload:** `POST .../presign` → backend tạo `CourseVideoEntity` PENDING, key, ký PUT → trả `{videoId, uploadUrl}` → browser `PUT` file **thẳng lên S3** → `PATCH .../{id}/complete {durationSeconds}` → READY.
**Xem:** `GET .../videos` → kiểm tra ghi danh → ký GET cho từng video READY (chưa READY → `url: null`) → `<video src=url>`. Mỗi lần gọi ký lại link mới.
**Mấu chốt:** file nặng **không đi qua backend**; backend chỉ kiểm tra quyền + ký.

### 3.5 Chuyện gì xảy ra nếu…
| Tình huống | Kết quả |
|---|---|
| URL không chữ ký | `403 AccessDenied` (bucket private) |
| Sửa `/videos/42` → `/videos/43` trong link | `403 SignatureDoesNotMatch` |
| Dùng link upload sau 20' | `403 Request has expired` |
| Dùng link PUT để GET | `403 SignatureDoesNotMatch` |
| Chưa ghi danh gọi `GET .../videos` | backend chặn, không ký |
| Copy link xem gửi bạn | **xem được tối đa 60'** ⚠️ |
| Server thiếu credentials gọi presign | lỗi → `9999` (lý do của `e44dfd6`) |

### 3.6 Điểm yếu / cải tiến
1. Link xem chia sẻ được trong 60' → rút TTL, CloudFront signed URL, HLS có token.
2. `completeUpload` tin client: không kiểm tra file có thật trên S3 (`headObject`), không kiểm tra `durationSeconds` → dùng `headObject` hoặc S3 Event Notification.
3. Link upload không giới hạn dung lượng / loại file → presigned POST với `content-length-range`, `Content-Type`.
4. Browser PUT lên S3 cần bật **CORS** trên bucket (cấu hình ở AWS Console, không nằm trong code).

> Bảo vệ: *"Video lưu S3 bucket private, DB chỉ lưu key. Upload: backend kiểm tra quyền sở hữu, ký presigned URL PUT hạn 15', browser upload thẳng lên S3 nên file nặng không qua server. Xem: kiểm tra đã ghi danh, ký URL GET hạn 60'. Chữ ký SigV4 bao gồm bucket, key, method, thời hạn nên sửa bất kỳ phần nào S3 đều từ chối. Secret key không nằm trong code, SDK đọc từ biến môi trường hoặc IAM role."*

---

## 4. Flow khoá học — CourseServiceImpl

📂 `service/implementation/CourseServiceImpl.java`, `repositories/course/CourseRepository.java`, `dto/response/PageResponse.java`

### 4.1 Vòng đời
```
create (DRAFT) ──► update (nhiều lần) ──► publish (PUBLISHED, 1 chiều)
```
| Method | Kiểm tra | Ghi chú |
|---|---|---|
| `create` | `@PreAuthorize` INSTRUCTOR; `getCurrentUser()` → instructor | `status = DRAFT`, `applyPricing`, `generateUniqueSlug` |
| `update` | `requireOwnedCourse` | ghi đè title/description/thumbnail/category/price |
| `publish` | `requireOwnedCourse`; phải đang DRAFT | DRAFT → PUBLISHED, gọi lại → `COURSE_ALREADY_PUBLISHED` 5005 |
| `myCourses` | `getCurrentUser()` | mọi trạng thái kể cả DRAFT |
| `getDetail` | public; DRAFT chỉ chủ khoá/admin thấy | khách → `COURSE_NOT_FOUND` (không lộ sự tồn tại) |
| `search` | public | chỉ PUBLISHED, có phân trang |

### 4.2 `requireOwnedCourse` — chống IDOR
```java
CourseEntity course = courseRepository.findByUuid(uuid).orElseThrow(COURSE_NOT_FOUND);
UserEntity currentUser = currentUserProvider.getCurrentUser();
if (!course.getInstructor().getId().equals(currentUser.getId()) && currentUser.getRole() != UserRole.ADMIN)
    throw new AppException(ErrorCode.COURSE_NOT_OWNER);   // 5004, 403
```
- `@PreAuthorize` chỉ biết "là instructor"; dòng này kiểm tra "**khoá của mình**".
- ⚠️ Nhánh ADMIN trong service **không bao giờ tới được** ở `update`/`publish` vì controller đã chặn `hasAuthority('ROLE_INSTRUCTOR')` → admin bị 403 từ trước. Hoặc nới controller (`hasAnyAuthority('ROLE_INSTRUCTOR','ROLE_ADMIN')`), hoặc bỏ nhánh ADMIN cho nhất quán.

### 4.3 `getDetail` — không lộ khoá DRAFT
```java
if (course.getStatus() != CourseStatus.PUBLISHED && !isOwnerOrAdmin(course))
    throw new AppException(ErrorCode.COURSE_NOT_FOUND);   // cố ý 404 chứ không 403
```
- Trả **404** thay vì 403 → người ngoài không biết khoá đó có tồn tại.
- Video trả **metadata, không kèm URL** (`toResponse(video, null)`) → muốn xem phải qua `/videos` sau khi ghi danh.

### 4.4 Giá — `applyPricing`
- `price` null → 0; `currency` null → `"USD"`, luôn `toUpperCase()`.
- `isFree = price == 0` → **suy ra từ giá**, không cho client gửi `isFree` (tránh mâu thuẫn "free nhưng giá 50$").
- So sánh `BigDecimal` bằng `compareTo` chứ không `equals` (`0.00.equals(0)` = false vì khác scale).
- Tiền dùng `BigDecimal` / `NUMERIC(10,2)`, không dùng `double` (sai số làm tròn).

### 4.5 Slug — `slugify` + `generateUniqueSlug`
```
"Lập trình Java cơ bản!"  → NFD tách dấu → xoá dấu → lowercase → ký tự lạ thành "-" → bỏ "-" đầu/cuối
→ "lap-trinh-java-co-ban"     (trùng → "-2", "-3", …)
```
- Slug dùng cho URL đẹp/SEO; hiện route dùng `uuid`, slug chỉ trả trong DTO.
- `đ` **không** bị tách bởi NFD (là ký tự riêng, không phải `d` + dấu) → bị thay thành `-` (vd "Đồ án" → "-o-an" → "o-an"). Muốn đúng phải thay `đ→d` trước.
- ⚠️ Race: 2 request cùng tiêu đề cùng lúc đều thấy slug chưa tồn tại → DB `UNIQUE` ném `DataIntegrityViolationException` → 500.

### 4.6 Tìm kiếm + phân trang
```java
var pageable = PageRequest.of(page, size, Sort.by(DESC, "createdAt"));
courseRepository.search(PUBLISHED, keyword, categoryId, pageable).map(courseMapper::toSummary);
```
```sql
WHERE c.status = :status
  AND (:keyword IS NULL OR LOWER(c.title) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
  AND (:categoryId IS NULL OR c.category.id = :categoryId)
```
- **Bộ lọc tuỳ chọn** bằng `:param IS NULL OR ...` → 1 query cho mọi tổ hợp lọc.
- `CAST(:keyword AS string)`: Postgres JDBC không suy ra kiểu cho tham số null → lỗi `lower(bytea)`.
- Trả `Page<T>` → gói vào `PageResponse` (`content, page, size, totalElements, totalPages`) → frontend làm phân trang. Spring chạy thêm 1 câu `COUNT` để tính tổng.
- `@Transactional` bắt buộc: `open-in-view=false`, mapper đọc `category`/`instructor` LAZY.
- `page` bắt đầu từ **0**; mặc định `size=10`.
- Điểm yếu: `size` không giới hạn (gọi `size=100000`); `LIKE '%x%'` không dùng được index → full scan khi dữ liệu lớn (cải tiến: full-text search của Postgres).

### 4.7 Điểm yếu khác
- `publish` không kiểm tra khoá có ít nhất 1 video READY → publish được khoá rỗng.
- Không có unpublish / xoá khoá học.

> Bảo vệ: *"Khoá học tạo ra ở trạng thái DRAFT, chỉ chủ khoá sửa và publish được. @PreAuthorize kiểm tra role, requireOwnedCourse kiểm tra quyền sở hữu để chống IDOR. Khoá DRAFT trả 404 với người ngoài để không lộ sự tồn tại. Tìm kiếm chỉ trên khoá PUBLISHED, lọc tuỳ chọn bằng :param IS NULL OR …, phân trang bằng Pageable."*

---

## 5. Upload video & xem video — CourseVideoServiceImpl (code flow)

📂 `controller/CourseVideoController.java` (`@RequestMapping("/courses/{uuid}/videos")`), `service/implementation/CourseVideoServiceImpl.java`, `entities/course/CourseVideoEntity.java`, `enums/UploadStatus.java` (PENDING / READY / FAILED)

### Flow 7 — `POST /courses/{uuid}/videos/presign` → `requestUpload`
- Filter: POST → không public → cần đăng nhập. Controller: `@PreAuthorize` INSTRUCTOR, `@Valid VideoPresignRequest(@NotBlank @Size(max=200) title)`.
- Service (`@Transactional`):
  1. `requireOwnedCourse(courseUuid)` → `findCourse` (404/5003) + kiểm tra chủ khoá (403/5004).
  2. `new CourseVideoEntity()`: title, `orderIndex = countByCourseId(...)` (video thứ n có index n-1), `uploadStatus = PENDING`.
  3. `save` lần 1 → INSERT → có `id` (IDENTITY). **Phải save trước vì key cần `video.getId()`.**
  4. `key = "courses/%s/videos/%d"` (uuid khoá + id video) → `setS3Key` → `save` lần 2 (UPDATE; về lý thuyết dirty checking tự làm).
  5. `presignPut(key)` → ký URL PUT 15' (không gọi mạng).
  6. Trả `VideoPresignResponse(videoId, s3PresignedPutUrl)`.
- SQL: SELECT course · SELECT user · SELECT COUNT videos · INSERT video · UPDATE s3_key.
- Lỗi: STUDENT → 403/3002 · khoá người khác → 403/5004 · title rỗng → 400/1001 · thiếu AWS credentials → 500/9999.

### (giữa 7 và 8) Browser `PUT` file thẳng lên S3 bằng `s3PresignedPutUrl` — backend không tham gia.

### Flow 8 — `PATCH /courses/{uuid}/videos/{videoId}/complete` → `completeUpload`
- Controller: `@PreAuthorize` INSTRUCTOR, 2 `@PathVariable` (`uuid`, `videoId`), `@Valid VideoCompleteRequest(@NotNull @Positive durationSeconds)`.
- Service (`@Transactional`): `requireOwnedCourse` → `requireVideo(course, videoId)` = `findByIdAndCourseId` (video phải **thuộc đúng khoá** → chống gửi videoId của khoá khác; 404/5006) → `setDurationSeconds` → `READY` → `toResponse(saved, null)`.
- ⚠️ Tin client: không `headObject` kiểm tra file có trên S3; `durationSeconds` do client gửi (frontend đọc metadata file); không kiểm tra đang PENDING (gọi lại nhiều lần được); `FAILED` chưa bao giờ được dùng.

### Flow 9 — `GET /courses/{uuid}/videos` → `listForViewing`
- Filter: `/courses/{uuid}/videos` 2 đoạn → **không** khớp `/courses/*` → cần đăng nhập. Controller: **không** `@PreAuthorize` (cả học viên lẫn giảng viên đều dùng).
- Service (không `@Transactional` — chạy được vì chỉ đụng `course.getInstructor().getId()`, proxy LAZY trả id không cần load):
  1. `findCourse` (404/5003)
  2. `requireEnrolledOrOwner`: chủ khoá/admin → qua; ngược lại `existsByUserIdAndCourseId` → không có → `NOT_ENROLLED` 403/5010.
  3. `findByCourseIdOrderByOrderIndexAsc` → với mỗi video: READY → `presignGet(s3Key)` (60'), khác → `null` (ẩn nhờ `NON_NULL`).
- SQL: SELECT course · SELECT user · SELECT EXISTS enrollment · SELECT videos. (Ký N link = tính toán cục bộ, không gọi S3.)
- Mỗi lần gọi ký **link mới**.

### So sánh 3 helper kiểm tra quyền
| Helper | Câu hỏi | Lỗi |
|---|---|---|
| `requireOwnedCourse` | là chủ khoá / admin? | 5004 |
| `requireEnrolledOrOwner` | đã ghi danh, hoặc chủ khoá / admin? | 5010 |
| `requireVideo` | video có thuộc khoá này? | 5006 |

### Điểm yếu thêm
- Comment `s3Key` trong entity ghi "null cho tới khi client hoàn tất upload" nhưng code set ngay ở `requestUpload` → comment sai.
- `orderIndex = count` → 2 request presign đồng thời lấy trùng index; xoá video giữa chừng làm lệch thứ tự.
- Video PENDING mãi (giảng viên bỏ ngang) không bao giờ được dọn; object trên S3 không gắn với DB nếu `complete` không được gọi.
- `requireOwnedCourse` bị **copy y hệt** ở `CourseServiceImpl` và `CourseVideoServiceImpl` → có thể gom vào 1 component (vd `CourseAccessGuard`).

## 6. Ghi danh & tiến độ

### Flow 10 — `POST /courses/{uuid}/videos/{videoId}/progress` → `recordProgress`
📂 `CourseVideoController.progress()` · `CourseVideoServiceImpl.recordProgress()` + `recalculateEnrollmentProgress()` · `entities/enrollment/VideoProgressEntity.java`, `EnrollmentEntity.java` · `repositories/enrollment/VideoProgressRepository.java`
- Ai gọi: trang học `/learn/{uuid}` gọi **định kỳ** trong lúc học viên xem video, gửi số giây đã xem.
- Controller: `@PreAuthorize` **STUDENT** (giảng viên không ghi tiến độ), `@Valid VideoProgressRequest(@NotNull @Min(0) watchedSeconds)`, trả `EnrollmentResponse` (tiến độ cả khoá).
- Service (`@Transactional`):
  1. `findCourse` → `getCurrentUser` → `enrollmentRepository.findByUserIdAndCourseId` (không có → `NOT_ENROLLED` 403/5010). Dùng `findBy` (lấy entity) chứ không `existsBy` vì cần cập nhật enrollment.
  2. `requireVideo(course, videoId)` (video phải thuộc khoá, 404/5006); video chưa READY → `VIDEO_NOT_READY` 400/5007.
  3. `findByEnrollmentIdAndVideoId(...).orElseGet(...)` → **upsert**: có rồi thì cập nhật, chưa có thì tạo mới (lần xem đầu).
  4. `watchedSeconds = Math.max(cũ, mới)` → không cho lùi tiến độ (tua lại xem không làm mất tiến độ).
  5. `completed = watched >= duration * 0.9`.
  6. `save(progress)` → `recalculateEnrollmentProgress`:
     - `progressPercent = round(số video completed / tổng số video × 100)` (tổng đếm **cả video PENDING**)
     - `progressPercent >= course.completionThresholdPercent` (mặc định 90) và `completedAt == null` → set `completedAt` **1 lần** (chỗ này về sau kích hoạt cấp chứng chỉ NFT).
  7. Trả `enrollmentMapper.toResponse(enrollment)` → `courseUuid, courseTitle, enrolledAt, progressPercent, completedAt`.
- SQL: SELECT course · SELECT user · SELECT enrollment · SELECT video (id+course_id) · SELECT video_progress · INSERT/UPDATE video_progress · SELECT COUNT videos · SELECT video_progress theo enrollment · UPDATE enrollments.

**⚠️ Lỗ hổng lớn ở Day 2A (động lực của tính năng chống tua Day 3):**
- `Math.max` chỉ chặn **lùi**, không chặn **nhảy vọt**. Gửi thẳng `{"watchedSeconds": 99999}` cho từng video bằng Postman → mọi video `completed` → khoá `completedAt` → (về sau) nhận chứng chỉ **không cần xem giây nào**.
- Day 3 (`93f5976`) sửa bằng `boundWatchedSeconds`: lần đầu ≤ 15s, các lần sau chỉ tăng theo thời gian thực đã trôi (`last_reported_at`) + 10s.
- Khi bảo vệ: *"Phiên bản đầu chỉ chặn lùi tiến độ nên có thể gian lận bằng cách gửi số giây lớn. Em đã phát hiện và bổ sung giới hạn theo thời gian thực ở server."*

**Điểm yếu khác:** tổng video đếm cả PENDING (thêm video mới làm % giảm); lần xem đầu của 2 request đồng thời → 2 INSERT → `UNIQUE(enrollment_id, video_id)` → 500; `completedAt` không bao giờ reset.

### Flow 11 — Ghi danh khoá free: `POST /courses/{uuid}/enroll` → `EnrollmentServiceImpl.enrollFree`
- **Màn hình:** trang chi tiết khoá, nút **Enroll now** (chỉ hiện khi: không phải chủ khoá, chưa ghi danh, khoá free). Bấm → request không body → thành công thì chuyển sang `/learn/{uuid}`.
- **Backend 3 phần:**
  1. Kiểm tra **khoá**: tồn tại · PUBLISHED (DRAFT → 404/5003, không lộ) · **free** (trả phí → 400/5008 — chặn vào học khoá trả phí bằng Postman).
  2. Kiểm tra **người**: `existsByUserIdAndCourseId` → đã có → 400/5009.
  3. Tạo **học bạ**: chỉ set `user` + `course`; tự có `progressPercent=0`, `enrolledAt` (`@PrePersist`), `completedAt=null`, `orderItemId=null` (free, không qua đơn hàng).
- **DB:** `enrollments` thêm 1 dòng (Lan, Java, 0%). Từ đó Flow 9 trả link xem, Flow 10 có học bạ để cập nhật.
- Ở Day 2A đây là **cách duy nhất** tạo `enrollments`; khoá trả phí tạo ở Day 2B (sau Stripe, có `order_item_id`).
- Điểm yếu: 2 request đồng thời → `UNIQUE(user_id, course_id)` chặn nhưng trả 500; FE hiện "Enroll now" cho khách chưa đăng nhập nhưng không chuyển sang login như "Add to cart".

### Flow 12 — `GET /enrollments/mine` → `myEnrollments`
- **Màn hình:** trang **My Learning**; ngoài ra trang chi tiết khoá (chọn nút Enroll / Continue learning) và trang `/learn` (nạp lại % đã lưu) cũng gọi.
- **Backend:** `getCurrentUser` → `findByUserId` → map `EnrollmentResponse`. Chỉ đọc. Không tham số — "của tôi" lấy từ token. `@Transactional` vì mapper đọc `course` LAZY.

## 6b. Category

### Flow 13 — `GET /categories` → `CategoryServiceImpl.list`
- **Màn hình:** hàng nút danh mục ở trang chủ, dropdown Category ở form tạo/sửa khoá.
- Public (`PUBLIC_GET`), không `@PreAuthorize`. `findAll()` → `CategoryResponse(id, name)`.

### Flow 14 — `POST /categories` → `create`
- **Màn hình:** admin `/admin/categories`, ô "New category name" + nút thêm.
- `@PreAuthorize` **ADMIN**; `@Valid CategoryCreateRequest(@NotBlank @Size(max=100) name)`.
- `existsByName` → trùng → 400/5002 → tạo `CategoryEntity(name)` → INSERT.
- **DB:** `categories` thêm 1 dòng (`name` UNIQUE ở DB làm lớp chặn cuối).
- Điểm yếu: so tên **phân biệt hoa thường** ("Java" và "java" cùng tồn tại được); không trim (" Java"); `findAll()` không sắp xếp; trả `id` Long chứ không `uuid` (chấp nhận được: dữ liệu tra cứu công khai, không nhạy cảm). Nút sửa/xoá danh mục trên FE thuộc commit sau, Day 2A chưa có backend.

## 7. Test
*(chưa ôn)*
