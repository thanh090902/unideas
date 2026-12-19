# Day 3A — Chống tua video + Lecture quiz + khoá bài (ôn chi tiết)

> Commit gốc: `93f5976`. Migration V4 → V7. Bản tóm tắt ngắn: `Day3A_Quiz_AntiSkip.md`.
> 📂 chính: `service/implementation/CourseVideoServiceImpl.java`, `QuizServiceImpl.java`, `controller/QuizController.java`, `entities/assessment/*`, `entities/enrollment/VideoProgressEntity.java`. FE: `components/VideoPlayer.tsx`, `app/learn/[uuid]/page.tsx`, `components/QuizPanel.tsx`, `components/QuizBuilder.tsx`.

## Mục lục
1. [Migration V4 → V7](#1-migration-v4--v7)
2. [Chống tua video](#2-chống-tua-video)
3. [Lecture quiz + khoá bài tuần tự](#3-lecture-quiz--khoá-bài-tuần-tự)
4. [Strict mode + 90%/98%](#4-strict-mode--2-mốc-90--98)
5. [Sửa / xoá video, thumbnail](#5-sửa--xoá-video-thumbnail-trang-instructorcoursesuuid)

---

## 1. Migration V4 → V7
```
V4  video_progress + last_reported_at          thời điểm lần báo tiến độ gần nhất (đồng hồ server)
V5  video_progress + first_pass_completed      đã xem hết lần đầu (98%) → mở khoá tua; chỉ false→true
    + lecture_quizzes (video_id UNIQUE → 1 video tối đa 1 quiz)
    + lecture_quiz_questions (options JSONB, correct_option_index, ON DELETE CASCADE)
    + quiz_attempts (quiz_id, user_id, score_percent, completed_at)
V6  courses + strict_progress_enabled (mặc định TRUE)
V7  courses + thumbnail_key (ảnh bìa trên S3)
```

---

## 2. Chống tua video

### Lỗ hổng Day 2A
`watchedSeconds = Math.max(cũ, gửi)` → chỉ chặn **lùi**, không chặn **nhảy vọt**. Postman gửi `99999` → xong video ngay.

### Hai lớp ở Day 3A
| Lớp | Ở đâu | Chặn gì | Tin được? |
|---|---|---|---|
| 1 | FE `VideoPlayer.tsx` → `clampAndSeek` | tua tới vượt đoạn đã xem | ❌ (DevTools/Postman vượt qua) — chỉ là trải nghiệm |
| 2 | BE `boundWatchedSeconds` | số giây lưu tăng nhanh hơn thời gian thật | ✅ lớp bảo vệ thật |

### Lớp 1 — Frontend
- Tự vẽ trình phát (thanh tua mặc định của `<video controls>` không chặn tin cậy được) → mọi kiểu tua (phím →/←, bấm, kéo thanh) đi qua **một cửa** `clampAndSeek`.
- Tua **lùi** luôn được. Tua **tới** chỉ tới `xa nhất đã xem + 4s` (`SEEK_TOLERANCE_SECONDS`), vượt → kéo về + cảnh báo. Phím mũi tên nhảy 5s (`ARROW_SEEK_SECONDS`).
- Xem tới 98% (`FIRST_PASS_THRESHOLD`) hoặc BE trả `firstPassCompleted = true` → tua tự do.
- Cho chọn tốc độ 0.5x–2x (`PLAYBACK_RATES`) — xem nhanh vẫn là xem.

### Khi nào FE gửi request tiến độ
`handleProgress` (gọi qua sự kiện `timeupdate`): gửi khi **vị trí video** (`currentTime`) cách lần gửi trước ≥ 8 giây. Là **8 giây của video**, không phải đồng hồ:
- 1x: 8 giây đồng hồ / lần · 2x: 4 giây / lần · Pause: không gửi · tua tới > 8s: gửi **ngay** · tua lùi: không gửi tới khi vượt lại mốc cũ + 8.
- Backend **không dùng** số 8 này.

### Lớp 2 — Backend `boundWatchedSeconds(progress, reportedSeconds)`
```java
int previous = progress.getWatchedSeconds();                         // số cũ trong DB
if (progress.getLastReportedAt() == null)                             // lần đầu xem video này
    return Math.max(previous, Math.min(reportedSeconds, 15));        // tối đa 15
long elapsedSeconds = Duration.between(lastReportedAt, LocalDateTime.now()).getSeconds();   // giây thật trôi qua (đồng hồ SERVER)
long allowedMax = previous + Math.round(Math.max(elapsedSeconds, 0) * 2.0) + 10;          // TRẦN
return (int) Math.max(previous, Math.min(reportedSeconds, allowedMax));                    // ← MẤU CHỐT
```
- `Math.min(gửi, trần)` → **không vượt trần**. `Math.max(cũ, …)` → **không lùi**.
- Trần **luôn được tính**, nhưng **chỉ được lưu khi số gửi > trần**; số gửi ≤ trần → lưu đúng số gửi.
- Sau đó `recordProgress` set `lastReportedAt = now()` → mốc cho lần sau.

**Vì sao `số cũ + giây thật × 2 + 10`:**
- `giây thật`: video không thể chạy nhanh hơn đồng hồ (ý tưởng cốt lõi).
- `× 2`: trình phát cho xem 2x — xem nhanh vẫn là xem thật.
- `+ 10`: dung sai cho mạng chậm / tab bị trình duyệt làm chậm → người xem thật không bị cắt oan.
- Lần đầu 15: chưa có mốc thời gian; FE gửi lần đầu ~giây 8, cộng đệm.
- Đánh đổi: nới → không cắt oan nhưng dễ gian lận hơn; siết → ngược lại.
- Backend **không đoán số thật**; chỉ chặn số "không thể xảy ra" (vượt trần). Ví dụ trần 25, thực tế 13, gửi 20 → vẫn lưu 20.

**Ví dụ request cách nhau 3s, 2s, 4s, 2s:**
| Req | Cách | Số cũ | Trần | Gian lận gửi 99999 → lưu | Xem thật 1x gửi → lưu |
|---|---|---|---|---|---|
| 1 | lần đầu | 0 | 15 | 15 | 8 → 8 |
| 2 | 3s | 15 / 8 | 15+6+10=31 / 8+6+10=24 | 31 | 11 → 11 |
| 3 | 2s | 31 / 11 | 31+4+10=45 / 11+4+10=25 | 45 | 13 → 13 |
| 4 | 4s | 45 / 13 | 45+8+10=63 / 13+8+10=31 | 63 | 17 → 17 |
| 5 | 2s | 63 / 17 | 63+4+10=77 / 17+4+10=31 | 77 | 19 → 19 |

### Hai mốc
| Ngưỡng | Cột | Ý nghĩa |
|---|---|---|
| 90% | `completed` | video tính là xong (cộng vào % khoá) |
| 98% | `first_pass_completed` | đã xem hết lần đầu → tua tự do mãi (chỉ set khi strict bật) |

### Tình huống
| | FE chặn? | BE cắt? | DB |
|---|---|---|---|
| 1x / 2x | không cần | không | đúng số thật |
| Phím → / bấm / kéo vượt đoạn đã xem | ✅ kéo về | không cần | không đổi |
| DevTools (`video.currentTime = 500`) / Postman | ❌ | ✅ | tăng ≤ trần (≈ +26 mỗi 8s đồng hồ → hiệu quả tối đa ~3.25x) |
| Đã xem hết 98% | mở khoá | không còn gì để chặn | giữ ≥ mốc cũ |
| Tua lùi | luôn được | — | không bao giờ giảm (cả 2 chế độ) |
| Khoá **tắt strict** | không khoá | ❌ chỉ `Math.max` (như Day 2A) | đúng số gửi |

### Lỗ hổng còn sót
`+10` cộng **theo từng request** → script gửi dồn dập (elapsed ≈ 0) vẫn được +10 mỗi lần → ~55 request đạt 90%. Sửa: rate limit, hoặc chỉ cộng dung sai khi đã trôi qua đủ thời gian.

### Bài nói khi bảo vệ
> *"Chống tua có hai lớp. Frontend: em tự viết trình phát vì thanh tua mặc định không chặn tin cậy được; tua lùi thoải mái, tua tới vượt đoạn đã xem bị kéo về; xem hết 98% thì được tua tự do. Nhưng frontend vượt qua được bằng DevTools hoặc gọi thẳng API, nên lớp thật ở backend: server tự đo thời gian thực giữa 2 lần báo, chỉ cho số giây tăng tối đa gấp đôi thời gian đó cộng 10 giây — gấp đôi cho xem 2x, 10 giây là dung sai mạng chậm; vượt thì chỉ lưu bằng trần, và tiến độ không bao giờ giảm. So với Udemy bản thường (tự tick hoàn thành được), ở đây không thể đạt tiến độ mà không thật sự để video chạy. Điểm yếu còn lại: dung sai cộng theo từng request nên script dồn dập vẫn đẩy nhanh được — hướng sửa là rate limit."*

**Demo:** kéo thanh trượt tới cuối → bị kéo về · Postman gửi `{"watchedSeconds": 99999}` → DB / response chỉ 15 · chỉ dòng `return (int) Math.max(previous, Math.min(reportedSeconds, allowedMax));`.

---

## 3. Lecture quiz + khoá bài tuần tự

### Ý tưởng
Giảng viên gắn **quiz nhỏ** vào cuối video (không bắt buộc, 1 video tối đa 1 quiz). Học viên phải **làm** (không cần đạt điểm) quiz của bài trước thì mới mở được bài sau. Quiz chỉ nộp được khi đã **xem xong** video đó (strict bật).

### Endpoint (`QuizController` — 2 nhóm route nên không có `@RequestMapping` chung)
| Request | Quyền | Service |
|---|---|---|
| `POST /courses/{uuid}/videos/{videoId}/quiz` | INSTRUCTOR + chủ khoá | `createOrUpdate` |
| `GET /courses/{uuid}/videos/{videoId}/quiz` | đã ghi danh hoặc chủ khoá | `getForViewing` |
| `POST /quiz/{quizId}/attempts` | STUDENT + đã ghi danh | `submitAttempt` |

### Flow A — Giảng viên tạo/sửa quiz
- **Màn hình:** `/instructor/courses/{uuid}`, cạnh mỗi video có nút mở **QuizBuilder** → nhập tiêu đề, câu hỏi, 2–6 lựa chọn, đánh dấu đáp án đúng → lưu.
- **Validate:** `title` @NotBlank; `questions` @NotEmpty; mỗi câu `options` 2–6 phần tử, `correctOptionIndex ≥ 0`; service thêm: `correctOptionIndex < options.size()` (không thì 400/1001).
- **Service:** `requireOwnedCourse` + `requireVideo` → `findByVideoId` (có → sửa, chưa → tạo) → `questions.clear()` rồi thêm lại toàn bộ câu (thay thế cả bộ) → `save` (cascade ALL + orphanRemoval → câu cũ tự bị xoá, câu mới tự INSERT).
- **DB:** `lecture_quizzes` 1 dòng/video · `lecture_quiz_questions` nhiều dòng, `options` lưu **JSONB** (`["A","B","C"]`) qua `@JdbcTypeCode(SqlTypes.JSON)`.

### Flow B — Học viên xem quiz
- **Màn hình:** trang `/learn/{uuid}`; mỗi lần đổi video FE gọi `quizApi.get` → có quiz → banner "This lecture has a quiz" + nút **Preview the quiz** (chưa xem xong) / **Take the quiz** (đã xem xong); 404 → không có quiz.
- **Service:** `requireEnrolledOrOwner` + `requireVideo` → không có quiz → 404/11001.
- **Bảo mật:** `QuizMapper` / `QuizQuestionResponse` **không bao giờ chứa `correctOptionIndex`** → không đọc được đáp án từ API trước khi nộp.

### Flow C — Học viên nộp quiz
- **Request:** `POST /quiz/{quizId}/attempts` `{ answers: [{questionId, selectedOptionIndex}, …] }`.
- **Service 4 phần:**
  1. Tìm quiz → khoá học (`quiz.getVideo().getCourse()`) → phải có học bạ (403/5010).
  2. **Strict bật** → video của quiz phải `completed` (xem ≥ 90%) → không thì 403/11003 "Finish watching this lecture before submitting its quiz" (chặn: vào video, không xem, làm quiz ngay để mở bài sau).
  3. Số câu trả lời phải đúng bằng số câu hỏi, mọi `questionId` phải thuộc quiz → không thì 400/11002. Chấm: so `correctOptionIndex`.
  4. Lưu `quiz_attempts` (score_percent) → trả `scorePercent` + **kết quả từng câu kèm đáp án đúng** (chỉ lộ đáp án **sau** khi nộp).
- **FE:** toast "You scored X% - the next lecture is now unlocked!" → `onSubmitted = refreshVideos` → tải lại danh sách → bài sau hết khoá.

### Khoá bài tuần tự
- `isQuizPending(video, user)` = video có quiz **và** user **chưa có attempt nào** (`existsByQuiz_IdAndUser_Id`) — "phải làm" chứ không "phải đạt".
- **`listForViewing`** (GET videos): duyệt video theo thứ tự; gặp video có quiz chưa làm → **mọi video sau nó** `locked = true` và **không ký `playbackUrl`**. Chủ khoá / admin (không có học bạ) → không khoá. Strict tắt → không khoá.
- **`recordProgress`**: strict bật và `isVideoLocked` (có video **trước** nó còn quiz chưa làm) → 403/5011 `VIDEO_LOCKED` → không ghi tiến độ cho bài bị khoá bằng Postman.
- Ví dụ khoá 3 video, video 42 có quiz: chưa làm quiz 42 → 43, 44 khoá · xem 42 ≥ 90% → nộp quiz → `quiz_attempts` +1 → 43, 44 mở.

### 📌 Nhìn là hiểu (tóm tắt sau buổi ôn)

**1. Khi nào FE gọi request nào (Lan học bài 1 có quiz, 615 giây)**

| Lan làm gì | Request | DB | Màn hình |
|---|---|---|---|
| Bấm vào khoá → `/learn/{uuid}` (hoặc F5) | `GET videos` | — | bài 1 mở, bài 2–3 🔒 |
| Bấm Play | — | — | video chạy |
| Video tới giây 8, 16, 24… | `POST progress` mỗi 8 s | `video_progress` **tạo** ở lần đầu, rồi tăng dần | thanh % |
| Video hết | `POST progress` + `GET videos` | 615 / completed=true / firstPass=true | bài 1 ✓, nút **Take the quiz** |
| Submit quiz | `POST attempts` + `GET videos` | `quiz_attempts` +1 | bài 2–3 mở |

- `POST progress` = **GHI** liên tục · `GET videos` = **ĐỌC** để vẽ sidebar (chỉ 3 lúc: mở trang, video hết, nộp quiz xong).
- `video_progress` **không** có dòng khi mới vào trang; chỉ được tạo khi báo tiến độ lần đầu.

**2. Vòng lặp `listForViewing` — biến `locked` là "cờ truyền xuống bài sau"**

```
locked = false
mỗi video (theo orderIndex):
    isLockedForThisVideo = (có học bạ) && locked     ← đọc cờ của các bài TRƯỚC
    playbackUrl = !isLockedForThisVideo && READY ? ký link : null
    thêm vào kết quả
    nếu (có học bạ) && strict && isQuizPending(video) → locked = true   ← bật cờ cho các bài SAU
```
- Bài tự quyết định khoá/không **trước**, rồi mới xét quiz của chính nó → bài có quiz chưa làm vẫn **mở**, chỉ khoá các bài **sau** nó.
- Cờ đã bật thì không bao giờ tắt lại trong vòng lặp.
- Chủ khoá / admin (không có học bạ) → `locked` trả `null`, không khoá gì.

**3. `isQuizPending` — 3 trường hợp**

| Video | Kết quả | Khoá bài sau? |
|---|---|---|
| Có quiz, **chưa nộp** | true | ✅ khoá |
| Có quiz, **đã nộp** (điểm bao nhiêu cũng được) | false | ❌ |
| **Không có quiz** | false (`.orElse(false)`) | ❌ |

Ví dụ 42 (quiz đã nộp), 43 (không quiz, **chưa xem**), 44 (quiz chưa nộp), 45:
→ 42 ○ · 43 ○ · 44 ○ · 45 🔒.

**4. Luật cần nhớ:** khoá theo **QUIZ**, không theo **"xem hết"**.
- Xem hết video chỉ có tác dụng **cho phép nộp quiz** (strict: chưa `completed` → 403/11003).
- Bài **không có quiz** không bao giờ chặn bài sau → học viên bỏ qua được. Đây là thiết kế có chủ ý: giảng viên muốn bắt buộc bài nào thì gắn quiz vào bài đó.
- Hướng cải tiến (nếu thầy hỏi): strict bật thì khoá thêm khi bài trước chưa `completed`.

**5. Lấy quiz (`QuizServiceImpl.getForViewing`, `GET /courses/{uuid}/videos/{videoId}/quiz`)**
- Lấy **1 quiz của 1 video** (kèm danh sách câu hỏi), không phải danh sách nhiều quiz.
- FE gọi trong `useEffect([activeVideoId])` → **mỗi lần đổi video** (mở trang, bấm bài khác, auto-next). Bấm "Take/Preview the quiz" **không gọi API**, chỉ `setQuizState("shown")` dùng quiz đã cất.
- `quizState`: loading → `required` (có quiz, hiện banner) / `none` (404 = bài không có quiz, bình thường) → `shown` (mở QuizPanel).
- Service 4 lớp: khoá tồn tại (404) → `requireEnrolledOrOwner` (403) → `requireVideo` tìm theo **videoId + courseId** (chặn video khoá khác) → `findByVideoId` (404/11001).
- `QuizMapper` **không** đưa `correctOptionIndex` → DevTools cũng không thấy đáp án. DB: chỉ đọc.

**6. Nộp quiz (`submitAttempt`, `POST /quiz/{quizId}/attempts`)**
- Chọn đáp án chỉ lưu state FE `answers = {101: 2, 102: 1, 103: 1}`, **không gửi gì**. Nút Submit sáng khi `allAnswered && !isSubmitting && canSubmit`. Bấm → **1 request chứa cả 3 câu**, chấm cả bài một lần (không lộ đáp án sớm).
- Backend 4 bước (ví dụ đáp án đúng 101→2, 102→0, 103→1; Lan chọn 2,1,1):
  1. quiz → `quiz.getVideo().getCourse()` (tự lần ngược vì request chỉ có quizId) → phải có học bạ (403).
  2. Strict bật → `video_progress` bài đó phải `completed`; chưa có dòng → `.orElse(false)` → 403/11003.
  3. Map `questionsById`; `answers.size() == 3`? (400/11002); mỗi questionId phải có trong map (400/11002); so `.equals()` → 2/3 đúng → `round(2*100.0/3) = 67`.
  4. INSERT `quiz_attempts` (quiz 7, Lan, 67, completed_at) → trả điểm + từng câu **kèm đáp án đúng** (chỉ lộ sau khi nộp).
- Điểm thấp vẫn lưu, vẫn mở bài sau ("phải làm", không "phải đạt"). Làm lại → thêm dòng mới.
- **Không có cột "đã mở khoá"**: bài sau mở vì lần `GET videos` kế tiếp `existsByQuiz_IdAndUser_Id` = true → trạng thái khoá **tính lại mỗi lần đọc**.
- FE sau khi nộp: tô ✅/❌, khoá ô chọn, toast, `refreshVideos()`.

| Flow | Request | Hàm | DB |
|---|---|---|---|
| A tạo/sửa | `POST .../videos/{id}/quiz` | `createOrUpdate` | ghi quiz + câu hỏi |
| B lấy quiz | `GET .../videos/{id}/quiz` | `getForViewing` | đọc, giấu đáp án |
| C nộp | `POST /quiz/{quizId}/attempts` | `submitAttempt` | +1 `quiz_attempts` |
| (sidebar) | `GET .../videos` | `listForViewing` | đọc, hỏi `isQuizPending` |

### Điểm yếu
- ⚠️ **QuizBuilder reset đáp án đúng về 0 khi sửa quiz:** `QuizMapper` dùng chung cho học viên và giảng viên nên không trả `correctOptionIndex`; FE đặt tạm mọi câu `correctOptionIndex: 0`. Giảng viên mở lại chỉ sửa tiêu đề rồi Save → **mọi đáp án đúng thành lựa chọn đầu tiên**. Sửa: endpoint riêng cho chủ khoá trả kèm đáp án.
- Gửi **trùng `questionId`** (2 lần câu đúng, bỏ câu khác): số lượng vẫn khớp, mọi id đều thuộc quiz → câu đúng được **đếm 2 lần** → điểm sai. Sửa: kiểm tra tập id không trùng / bằng đúng tập câu hỏi.
- Làm lại không giới hạn; sau lần đầu đã biết đáp án (chấp nhận được vì quiz chỉ là "phải làm").
- `getForViewing` cho xem trước quiz của cả video đang bị khoá (cố ý: preview).
- Bài không có quiz không bắt buộc xem → có thể bỏ qua (thiết kế có chủ ý, xem mục 📌 4).
- `isVideoLocked` / `listForViewing` gọi `isQuizPending` cho từng video → nhiều query (N+1) khi khoá có nhiều video.

---

## 4. Strict mode + 2 mốc 90% / 98%

### Bật/tắt ở đâu
- Checkbox **"Require students to watch lectures in order"** ở `/instructor/courses/new` và `/instructor/courses/{uuid}` → đi chung `POST/PUT /courses/{uuid}` (field `strictProgressEnabled`), không có endpoint riêng.
- `create`: null → **true** (mặc định nghiêm) · `update`: null → **giữ nguyên** (không vô tình đổi).
- V6: `strict_progress_enabled BOOLEAN NOT NULL DEFAULT TRUE` → khoá cũ tự bật.

### Cột này được đọc ở 4 chỗ backend
| # | Nơi | Bật | Tắt |
|---|---|---|---|
| ① | `recordProgress` tính giây | `boundWatchedSeconds` | `Math.max(cũ, mới)` |
| ② | `recordProgress` kiểm tra khoá | `isVideoLocked` → 403/5011 | bỏ qua |
| ③ | `listForViewing` | quiz chưa làm → khoá bài sau | không khoá |
| ④ | `submitAttempt` | phải `completed` (403/11003) | nộp lúc nào cũng được |
FE (`/learn`) dùng mẫu `!strict || điều_kiện` cho: tua (`firstPassCompleted`), nút Submit (`completed`), chữ Take/Preview.

### 90% vs 98% (ví dụ video 615 s)
| Mốc | Cột | Người dùng thấy | Dùng ở đâu |
|---|---|---|---|
| **90%** (≥ 553.5 s) | `completed` | **✓ xanh**, nút **Take the quiz**, % khoá tăng | sidebar `isDone`, `canSubmit`, `submitAttempt`, `recalculateEnrollmentProgress` (→ `completedAt` khoá) |
| **98%** (≥ 602.7 s) | `firstPassCompleted` | không thấy gì; **lần sau được tua tự do** | `VideoPlayer initialFirstPassCompleted` |
- **90% = "xem xong"**, 98% = "xem trọn" (chỉ để mở tua). Xem tới 570 s: có ✓ + làm quiz được, nhưng chưa tua tự do.
- Được tua tự do khi: `!strict || firstPassCompleted`.

### `recordProgress` gọn 5 phần
① kiểm tra (khoá, học bạ, video thuộc khoá, READY, strict && bị khoá → 403) → ② lấy/tạo dòng `video_progress` → ③ tính giây (strict ? bound : max) → ④ `completed` (tính lại mỗi lần) + `firstPassCompleted` (chỉ bật 1 lần) → ⑤ save + `recalculateEnrollmentProgress` → trả `EnrollmentResponse`.

### Đã xem xong rồi, hàm có chạy lại không?
- **Có**: FE gửi mỗi 8 s khi video đang phát, không phân biệt đã xem hay chưa.
- Nhưng số liệu giữ nguyên: `Math.max(615, 8) = 615` → `completed` vẫn true (số giây không bao giờ lùi); `firstPassCompleted` có `if (!...)` chặn và không chỗ nào ghi false.

### Cờ `firstPassCompleted` — vì sao có điều kiện `strict`
```java
if (strict && !progress.getFirstPassCompleted() && duration != null && watched >= duration * 0.98)
    progress.setFirstPassCompleted(true);   // một chiều, không có else
```
- Bỏ `strict`: khoá tắt strict → Lan kéo tới cuối → cờ true vĩnh viễn → thầy bật lại strict cũng vô ích.
- Nguyên tắc: **DB chỉ lưu sự thật đã xảy ra**; trạng thái phụ thuộc cấu hình ("được tua vì khoá dễ", "bài mở vì đã làm quiz") thì **tính lúc đọc**.

### Ai báo `firstPassCompleted` cho FE?
- **`GET /courses/{uuid}/videos`** → `listForViewing` → `CourseVideoMapper.toResponse(video, url, progress, locked)` → `CourseVideoResponse.firstPassCompleted` (chưa có dòng progress → null → FE `!!` thành false).
- `POST progress` trả `EnrollmentResponse` (chỉ `progressPercent`, `completedAt` của cả khoá) → **không** có cờ. FE biết cờ mới khi gọi lại `GET videos` (video hết / nộp quiz / F5).

### Bài nói khi bảo vệ
"Mỗi khoá có công tắc strict mode, mặc định bật: chống tua, khoá bài theo quiz, bắt xem xong mới nộp quiz. Tắt cho khoá ôn tập. Udemy không có lựa chọn này. Em chỉ lưu 1 cột boolean; quyền 'được tua', 'được nộp' tính lúc đọc nên giảng viên bật lại thì áp dụng ngay."

### Điểm yếu
- Tắt rồi bật lại: học viên đã nhảy bài giữ nguyên `completed` cũ (vẫn phải làm quiz mới mở bài sau).

## 5. Sửa / xoá video, thumbnail (trang `/instructor/courses/{uuid}`)

### A. Đổi tên — `PATCH /courses/{uuid}/videos/{id}` `{title}`
`requireOwnedCourse` (403) → `requireVideo` (404) → `setTitle` → save. Chỉ đổi cột `title`.

### B. Xoá — `DELETE /courses/{uuid}/videos/{id}` (FE `window.confirm` trước)
Xoá **từ lá lên gốc** vì khoá ngoại: `quiz_attempts` → `lecture_quizzes` (câu hỏi tự xoá: cascade ALL + orphanRemoval) → `video_progress` → `course_videos`.
- File trên S3 **không xoá** (chỉ có `S3Presigner`, không có quyền delete) → file mồ côi, đánh đổi chấp nhận được.
- Quiz mất → `GET videos` sau tự hết khoá bài sau (khoá tính lúc đọc).

### C. Ảnh bìa (V7 `thumbnail_key`) — cùng cơ chế presign với video
FE 3 bước: `POST /courses/{uuid}/thumbnail/presign` → `PUT` file **thẳng lên S3** → `PATCH /courses/{uuid}/thumbnail/complete`.
| | Video (Day 2A) | Ảnh bìa (Day 3A) |
|---|---|---|
| Bước ① presign | **tạo dòng** `course_videos` PENDING, trả `videoId` + link PUT | **không ghi DB**, chỉ trả link PUT |
| Key S3 | `courses/{uuid}/videos/{videoId}` (mỗi video 1 key) | `courses/{uuid}/thumbnail` (**cố định**, upload lại = ghi đè) |
| Bước ③ complete | gửi `durationSeconds` → READY | không body → `setThumbnailKey` |
| Hiển thị | `playbackUrl` = presign GET (60 phút) | `resolveThumbnailUrl`: có key → presign GET, không → `thumbnail_url` cũ |
- Thêm cột mới chứ không sửa `thumbnail_url` → **tương thích ngược** với khoá tạo trước V7 (URL gõ tay).
- Bucket private → luôn ký link GET khi trả về, không lưu URL cố định.

### Điểm yếu
- ⚠️ **Xoá bài không tính lại % khoá**: `deleteVideo` không gọi `recalculateEnrollmentProgress` → Lan xong 2/3 (67%), xoá 1 bài đã xong → lẽ ra 50% nhưng vẫn 67% đến lần báo tiến độ sau.
- ⚠️ **Trùng `orderIndex` sau khi xoá**: upload mới dùng `orderIndex = countByCourseId` → bài 0,1,2, xoá bài 1 còn 0,2 → upload mới count=2 → **trùng 2** → thứ tự (và chuỗi khoá theo quiz) không xác định. Sửa: `max(orderIndex)+1` hoặc đánh lại số khi xoá.
- File mồ côi trên S3.
- `completeThumbnailUpload` / `completeUpload` tin client (không `HeadObject`, không kiểm tra Content-Type).
