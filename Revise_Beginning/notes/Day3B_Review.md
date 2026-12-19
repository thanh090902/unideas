# Day 3B — Bài kiểm tra giữa kỳ / cuối kỳ có chống gian lận (ôn chi tiết)

> Ghi chú ôn tập của tôi (khác `Day3B_Exam.md` do Claude Code viết). Ví dụ xuyên suốt: khoá Java, đề **MIDTERM** 30 phút, đậu 70%, tối đa 2 lần, ngân hàng 4 câu, mỗi lượt rút 3 câu.

## Mục lục
1. [Các bảng DB mới (V8, V9)](#1-các-bảng-db-mới-v8-v9)
2. [Giảng viên tạo / sửa đề](#2-giảng-viên-tạo--sửa-đề)
3. [Học viên xem danh sách + bắt đầu thi](#3-học-viên-xem-danh-sách--bắt-đầu-thi) · [3b. Trả lời từng câu](#3b-trả-lời-từng-câu--post-examsattemptsattemptuuidanswer)
4. [Nộp bài, chấm điểm, tự nộp khi hết giờ](#4-nộp-bài-chấm-điểm-tự-nộp-khi-hết-giờ)
5. [Log gian lận + dashboard giảng viên](#5-log-gian-lận--dashboard-giảng-viên) · [Hỏi đáp](#hỏi-đáp-thêm) · [📌 Bảng demo](#-bảng-demo-5-cơ-chế-chống-gian-lận-và-code-ở-đâu)

### 5 cơ chế chống gian lận (câu mở đầu khi demo — Udemy không có)
1. **Giờ do server tính** (`expires_at`), hết giờ server tự nộp (`@Scheduled` mỗi 60 s).
2. **Rút đề ngẫu nhiên** từ ngân hàng → mỗi người một bộ câu.
3. **Xáo đáp án** riêng từng lượt.
4. **Làm từng câu, không quay lại** (server chỉ đưa câu hiện tại).
5. **Ghi log** chuyển tab / thoát fullscreen / copy / paste → giảng viên xem dashboard.

| Quiz (Day 3A) | Exam (Day 3B) |
|---|---|
| cuối mỗi video, "phải làm" là đủ, làm lại không giới hạn | bài thi thật: giờ, đậu/rớt, giới hạn lượt, chống gian lận |

---

## 1. Các bảng DB mới (V8, V9)

```
course_exams (cấu hình đề)                      UNIQUE(course_id, type) → mỗi khoá ≤ 1 MIDTERM + 1 FINAL
 ├── exam_question_bank (ngân hàng, giảng viên soạn; options JSONB, correct_option_index)
 └── exam_attempts (mỗi lượt thi)               status, started_at, expires_at, score_percent, passed, 2 cột đếm
       ├── exam_attempt_questions (câu ĐÃ RÚT – bản chụp)
       └── exam_proctor_events (log hành vi)
```
- `exam_attempts.status`: `IN_PROGRESS` · `SUBMITTED` (tự nộp) · `AUTO_SUBMITTED` (hết giờ) · `VOIDED`.
- `expires_at` = `started_at + time_limit` do **server** tính lúc bắt đầu, `updatable = false`.
- `tab_hidden_count`, `fullscreen_exit_count`: lưu sẵn tổng để dashboard không phải đếm log.
- Index `(status, expires_at)` cho job tự nộp.
- `ProctorEventType`: `TAB_HIDDEN`, `FULLSCREEN_EXIT`, `COPY_ATTEMPT`, `PASTE_ATTEMPT`.
- `FinalProjectApplication` thêm `@EnableScheduling`. ErrorCode 11004 → 11012.

### V9: "chụp" câu hỏi thay vì khoá ngoại sống
- V8: `exam_attempt_questions` giữ `question_id` (FK → ngân hàng) + `shuffled_option_order`.
- Vấn đề: thầy **xoá** câu → vỡ FK, không xoá được; thầy **sửa** câu → bài cũ của Lan bị hiển thị/chấm theo nội dung mới.
- V9: bỏ 2 cột đó, thêm `question_text`, `options` (**đã xáo**), `correct_option_index` (**vị trí trong mảng đã xáo**) → lượt thi đóng băng nội dung lúc thi.
  Ví dụ gốc `["2","4","8"]` đúng = 1 ("4") → xáo `["8","2","4"]` → lưu đúng = **2**.
- Giống `order_items` lưu giá lúc mua (Day 2B).
- Kỹ thuật: `ADD COLUMN ... NOT NULL DEFAULT ''` rồi `DROP DEFAULT` (dòng cũ có giá trị, dòng mới bắt buộc truyền).

---

## 2. Giảng viên tạo / sửa đề

| Lớp | File |
|---|---|
| FE | `app/instructor/courses/[uuid]/page.tsx` (thẻ Exams) · `components/ExamBuilder.tsx` · `lib/api/exam.ts` |
| BE | `ExamController` · `ExamCreateRequest` / `ExamQuestionRequest` · `ExamServiceImpl.createOrUpdate` / `getForEdit` · `CourseExamEntity` / `ExamQuestionEntity` · `ExamMapper.toResponse` / `toDetail` |

### Màn hình
Thẻ **Exams** luôn có 2 dòng Midterm / Final. Mở trang → `GET /courses/{uuid}/exams` (`listForStudent`, chủ khoá cũng gọi được nhờ `requireEnrolledOrOwner`) → chưa có → "Not created yet" + **Create**; có → "Giữa kỳ Java · 30 min · pass at 70% · 4 questions in bank" + **Attempts** + **Edit**.

### Request tạo/sửa (cùng 1 API)
```
POST /api/v1/courses/{uuid}/exams      (ROLE_INSTRUCTOR)
{ "type": "MIDTERM", "title": "Giữa kỳ Java", "timeLimitMinutes": 30, "passingScorePercent": 70,
  "maxAttempts": 2, "questionsPerAttempt": 3,
  "questions": [ { "questionText": "int chiếm bao nhiêu byte?", "options": ["2","4","8"], "correctOptionIndex": 1 }, ... ] }
```
### Các lớp kiểm tra
1. `@PreAuthorize ROLE_INSTRUCTOR` → học viên 403.
2. `@Valid` DTO: type NotNull · title ≤ 200 · time/maxAttempts/perAttempt > 0 · pass 1–100 · questions NotEmpty + **`@Valid` để kiểm từng câu** · options 2–6, mỗi option NotBlank · correct ≥ 0 → sai: 400/1001 (message = lỗi field đầu tiên).
3. `requireOwnedCourse` → 404/5003 · 403/5004 (giảng viên khác).
4. Nghiệp vụ: `correct >= options.size()` → 400/1001 · `perAttempt > questions.size()` → 400/11005.

### Service `createOrUpdate`
- `findByCourse_IdAndType(courseId, type)` → có: **sửa đề cũ**; không: `orElseGet` tạo object mới.
- set cấu hình → `getQuestions().clear()` → thêm lại toàn bộ câu (`setExam(exam)`) → `save(exam)`.
- `cascade = ALL` (tự INSERT câu mới) + `orphanRemoval = true` (tự DELETE câu bị clear) + `mappedBy = "exam"`.
- `@PrePersist` sinh `uuid`, `createdAt` (chỉ lần INSERT).
- Sửa đề: cùng dòng `course_exams` (cùng uuid); ngân hàng **xoá hết, thêm lại, id mới** → an toàn nhờ V9 (không còn FK từ lượt thi).
- Lượt đang thi không bị ảnh hưởng: `expires_at` và câu đã rút đã cố định.

### Response
`ExamMapper.toResponse` → `{ uuid, type, title, timeLimitMinutes, passingScorePercent, maxAttempts, questionsPerAttempt, questionBankSize: 4 }` — **không có câu hỏi/đáp án** (dùng chung trong danh sách cho học viên).

### Sửa đề: `GET /exams/{uuid}` → `getForEdit`
- `findExamByUuid` (404/11004) → `requireOwnedCourse(exam.getCourse().getUuid())` (lần ngược đề → khoá) → `toDetail` **kèm `correctOptionIndex`**.
- `ExamBuilder` có `examUuid` → `useEffect` gọi `getForEdit` → form hiện đúng đáp án cũ.
- **Khác quiz 3A**: quiz không có endpoint riêng cho giảng viên → mở sửa bị reset đáp án về 0. Exam tách `toResponse` (giấu) / `toDetail` (có đáp án).

### Điểm yếu
- ⚠️ Điều kiện `>` nhưng message/comment/FE nói "phải **nhiều hơn**" → ngân hàng 4 rút 4 vẫn lưu. Sửa `>=`.
- Không có API xoá đề.
- Mỗi lần Save, toàn bộ id câu hỏi đổi (xoá + thêm lại).
- `"type": "QUIZ"` (enum sai) có thể trả 500 thay vì 400 — cần thử Postman.
- Dùng `jakarta.transaction.Transactional` thay vì của Spring (vẫn chạy, ít tuỳ chọn hơn).

---

## 3. Học viên xem danh sách + bắt đầu thi

| Lớp | File |
|---|---|
| FE | `app/learn/[uuid]/page.tsx` (nút **Exams**) → `app/learn/[uuid]/exams/page.tsx` (`loadExams`, `handleStart`, đồng hồ) · `lib/api/exam.ts` |
| BE | `ExamController.list` / `start` · `ExamServiceImpl.listForStudent` / `start` / `shuffledIndices` · `ExamAttemptRepository` · `ExamAttemptEntity`, `ExamAttemptQuestionEntity` · `ExamMapper.toQuestionView` |

### A. Danh sách — `GET /courses/{uuid}/exams` (không `@PreAuthorize`, quyền ở service)
- `requireEnrolledOrOwner` → mỗi đề: `findByExam_IdAndUser_Id` → `attemptsUsed` (chỉ đếm SUBMITTED + AUTO_SUBMITTED), `attemptsRemaining = max(0, max - used)`, `bestScorePercent` (bỏ null), `passed` (`Boolean.TRUE.equals` tránh NPE khi null).
- Response: `[{ exam: {uuid,...,questionBankSize}, attemptsUsed: 0, attemptsRemaining: 2, bestScorePercent: null, passed: false }]` — không có câu hỏi.
- Nút: hết lượt → "No attempts left" (xám) · đã thi → "Retake exam" · chưa → "Start exam".

### B. Bắt đầu — `POST /exams/{examUuid}/start` (ROLE_STUDENT, **không body**)
FE `handleStart`: gọi start → `setAttempt(...)` → `requestFullscreen?.().catch()` (bị từ chối vẫn thi).

Service `start` 5 đoạn:
1. `findExamByUuid` (404/11004) → đề → khoá → `existsByUserIdAndCourseId` (403/5010).
2. `existsBy...Status(IN_PROGRESS)` → 400/11008 (chặn mở 2 tab, thi thử tab 1).
3. `countBy...StatusIn(SUBMITTED, AUTO_SUBMITTED) >= maxAttempts` → 400/11009 (Postman vượt nút xám).
4. Rút đề: **copy** ngân hàng ra list mới → `Collections.shuffle` → `subList(0, perAttempt)`. `[Q1..Q4]` → `[Q3,Q1,Q4,Q2]` → lấy `[Q3,Q1,Q4]`.
5. Tạo attempt: `status IN_PROGRESS`, `startedAt = now` (giờ server), `expiresAt = now + timeLimit` (`updatable = false`). Mỗi câu:
   - `shuffledIndices(3)` = `[2,0,1]` → options `["2","4","8"]` → `["8","2","4"]`
   - đúng mới = `shuffledIndices.indexOf(đúng gốc 1)` = **2** ("ô mới số 2 lấy từ ô cũ số 1")
   - chụp `questionText`, `options` đã xáo, `correctOptionIndex` mới, `orderIndex` 0,1,2
   - `save(attempt)` cascade → 1 dòng `exam_attempts` + 3 dòng `exam_attempt_questions`.

Response: `{ attemptUuid, expiresAt: "2026-12-18T21:30:00", currentQuestion: { attemptQuestionId: 31, questionText, options: ["Không","Có"] }, questionNumber: 1, totalQuestions: 3 }` — **không** đáp án, **không** câu 2–3, không id ngân hàng.

FE đồng hồ: mỗi giây tính `expiresAt − Date.now()` (không đếm giảm biến) → về 0 → `finishAttempt` (submit). Chỉnh đồng hồ máy chỉ làm hiển thị sai; backend so giờ server.

### Điểm yếu
- ⚠️ **F5 giữa bài = mất bài**: `attempt` chỉ ở state React; Start lại → 11008; không có API lấy lại lượt dở → chờ job tự nộp, mất 1 lượt. Sửa: `GET .../attempts/current` (repo `findFirst...IsNull...` có sẵn) hoặc `sessionStorage`.
- 2 request Start cùng lúc → 2 lượt IN_PROGRESS (không có ràng buộc DB). Sửa: partial unique index `WHERE status = 'IN_PROGRESS'`.
- Múi giờ: `LocalDateTime` không có offset → server UTC lệch 7 h với trình duyệt (project chính sửa ở `df1ced7`, V12).
- Không yêu cầu học xong mới được thi.
- `Collections.shuffle` dùng `Random`, không phải `SecureRandom`.

---

## 3b. Trả lời từng câu — `POST /exams/attempts/{attemptUuid}/answer`

### Màn hình + số request
Mỗi lần **1 câu**. 1 request **vừa lưu câu hiện tại, vừa trả câu kế**. Thi 3 câu = Start + 3 answer + 1 submit = **5 request**. Câu cuối nút đổi chữ "Submit exam" nhưng vẫn gọi `handleNext`; `finished: true` → FE tự gọi submit.

### FE
- Chọn radio chỉ đổi `selectedOption` (gửi **vị trí** trong mảng đã xáo).
- Nút `disabled={selectedOption === null || isSubmittingAnswer}` → chống bấm đúp (bấm đúp = trả lời luôn câu chưa thấy).
- `setAttempt({ ...attempt, question: res.nextQuestion, ... })` → giữ `expiresAt`, đồng hồ không reset.

### Request / DTO
`{ "selectedOptionIndex": 2 }` — **không có `attemptQuestionId`**. `@NotNull @Min(0)`; số quá lớn qua DTO, chặn ở service.

### Service `answer` (ví dụ đang ở câu 2, 21:12, hạn 21:30)
| Bước | Code | Chặn |
|---|---|---|
| 4a | `findByUuid` | 404/11006 |
| 4b | `requireOwnAttempt` | 403/11007 (làm hộ) |
| 4c | `status != IN_PROGRESS` | 400/11010 (sửa sau khi nộp) |
| 4d | `now.isAfter(expiresAt)` (giờ server) | 400/11011 — cần vì job chạy 60 s/lần, lượt hết giờ vẫn IN_PROGRESS tới 1 phút |
| 4e | `findFirstByAttempt_IdAndSelectedOptionIndexIsNullOrderByOrderIndexAsc` = `WHERE attempt_id=? AND selected IS NULL ORDER BY order_index LIMIT 1` | 400/11012 nếu hết câu |
| 4f | `selected >= options.size()` | 400/1001 |
| 4g | `setSelectedOptionIndex` + save — **không chấm** | |
| 4h | `total = attempt.getQuestions().size()` (LAZY → SELECT) | |
| 4i | gọi lại hàm 4e → câu kế | |
| 4j | có → `{finished:false, nextQuestion (không đáp án), questionNumber: orderIndex+1, total}`; không → `{finished:true, nextQuestion:null}` | |

- **Server quyết định "câu hiện tại"** = câu đầu tiên chưa trả lời → không quay lại, không nhảy cóc, không xem trước.
- **Auto-flush** (`FlushMode.AUTO`): trước query 4i Hibernate tự gửi `UPDATE` câu 32 xuống DB (chưa commit) → query thấy giá trị mới → ra câu 33. Không có flush thì câu 2 hiện lại.

DB sau request: câu 32 `selected` null → 2; `exam_attempts` không đổi.

### Điểm yếu
- Không có ân hạn độ trễ mạng (21:29:59.9 bấm, tới 21:30:00.2 → 11011).
- 2 request answer cùng lúc (Postman) cùng lấy 1 câu → ghi đè. Sửa: `@Lock(PESSIMISTIC_WRITE)`.
- 4 query/câu; `total` có thể dùng `countByAttempt_Id`.

---

## 4. Nộp bài, chấm điểm, tự nộp khi hết giờ

### `submit` được gọi khi nào
| # | Trường hợp | Ai gọi | Status |
|---|---|---|---|
| ① | trả lời xong câu cuối (`finished`) | FE `finishAttempt` | SUBMITTED |
| ② | đồng hồ FE về 0, trang còn mở | FE effect đồng hồ | SUBMITTED |
| ③ | đóng tab / F5 / mất mạng | **job** `@Scheduled` 60 s | AUTO_SUBMITTED |

### FE `finishAttempt`
`submittingRef` (useRef, đổi ngay, không render) chặn đồng hồ gọi nộp lần 2 → `submit` → `setResult` → `setAttempt(null)` → `exitFullscreen` → `loadExams()`.

### `POST /exams/attempts/{uuid}/submit` (ROLE_STUDENT, không body — câu trả lời đã lưu qua `answer`)
```java
findAttemptByUuid (404/11006) → requireOwnAttempt (403/11007)
if VOIDED → 400/11010
if IN_PROGRESS → gradeAttempt(attempt, SUBMITTED) + save     // idempotent: đã nộp → không chấm lại
return { scorePercent, passed, correctCount, totalCount, submittedAt }
```
- **Idempotent**: gọi lại (mạng chập, đồng hồ + nút cùng lúc, job đã chấm) → trả kết quả cũ, `submittedAt` không đổi. Test `submit_isIdempotent_whenAttemptAlreadySubmitted`.

### `gradeAttempt(attempt, finalStatus)` — dùng chung cho submit và job
`score = round(correct * 100.0 / total)` (total 0 → 0) · `passed = score >= exam.passingScorePercent` · set status (tham số) · `submittedAt = now`. Comment: FINAL + passed sẽ là điều kiện cấp NFT (Day 4).

### `countCorrect`
`selected != null && selected.equals(correct)` trên **cùng dòng bản chụp** (lợi ích V9: không quay về ngân hàng, không quy đổi). Chưa trả lời = sai. `!= null` đứng trước để `&&` chặn NPE.
Lan 3/3 → 100%, passed. DB: `exam_attempts` IN_PROGRESS → SUBMITTED, 100, true, 21:15:03; `exam_attempt_questions` **không đổi**.

### Response chỉ có tổng điểm
`{ scorePercent: 100, passed: true, correctCount: 3, totalCount: 3, submittedAt }` — **không** trả đáp án từng câu (khác quiz) vì còn lượt thi lại, ngân hàng nhỏ.

### Job `autoSubmitExpiredAttempts`
```java
@Scheduled(fixedRate = 60000) @Transactional        // cần @EnableScheduling ở FinalProjectApplication (thiếu → bị bỏ qua, không báo lỗi)
findByStatusAndExpiresAtBefore(IN_PROGRESS, now)    // WHERE status='IN_PROGRESS' AND expires_at < now → dùng index (status, expires_at)
→ rỗng thì return → mỗi lượt gradeAttempt(AUTO_SUBMITTED) → saveAll
```
- Không `requireOwnAttempt`: luồng nền, không JWT/SecurityContext, chấm của mọi người.
- 1 transaction cho cả vòng lặp.
- Minh: Start 21:00, làm câu 1 đúng, đóng tab → 21:30:00–21:30:41 khe hở (answer bị 4d chặn) → job 21:30:41 → 1/3 = 33%, AUTO_SUBMITTED. Không có job → kẹt IN_PROGRESS mãi, Start lại bị 11008.
- Sau đó `listForStudent`: 1/2 used, best 33%, Retake được.

### Ai bảo vệ "hết giờ"
FE đồng hồ (hiển thị + tự nộp) · `answer` 4d (chặn ghi sau giờ) · job (đóng lượt bỏ dở) · `expires_at updatable=false`.
> "Thời gian do server làm chủ, FE chỉ hiển thị. Sửa đồng hồ máy, đóng trình duyệt không kéo dài được; câu trả lời sau giờ bị từ chối, bài bỏ dở tự nộp trong 1 phút."

### Điểm yếu
- `submit` không kiểm hết giờ → gọi lúc 21:30:20 (trước job) ghi SUBMITTED thay vì AUTO_SUBMITTED (điểm vẫn đúng).
- Ngưỡng đậu không chụp: thầy đổi 70 → 80 khi Lan đang thi → Lan 75% bị rớt. Sửa: chụp vào attempt lúc start.
- Job + submit cùng lúc → cùng chấm (điểm giống, status/submittedAt tuỳ ai ghi sau). Sửa: `@Version`.
- Nhiều instance → mỗi server chạy job → cần ShedLock.
- `VOIDED` chưa có chỗ nào gán (dành cho "giảng viên huỷ bài gian lận").
- Nộp sớm bằng Postman (0 câu) được chấp nhận, mất 1 lượt (tự hại).
- Job: 2 query LAZY/lượt → `JOIN FETCH`.
- Chưa có test cho job (chỉ unit test Mockito cho submit/answer/start).

---

## 5. Log gian lận + dashboard giảng viên

### FE bắt hành vi (`exams/page.tsx`, effect theo `attempt?.attemptUuid`)
| Sự kiện trình duyệt | Điều kiện | `eventType` |
|---|---|---|
| `visibilitychange` | `document.hidden` (chỉ lúc ẩn, không lúc hiện lại) | TAB_HIDDEN |
| `fullscreenchange` | `!document.fullscreenElement` | FULLSCREEN_EXIT |
| `copy` / `paste` | luôn | COPY_ATTEMPT / PASTE_ATTEMPT |
- Dùng `attemptRef.current` (tránh stale closure). Cleanup gỡ listener khi hết lượt → không ghi oan.
- `examApi.proctorEvent`: **fire-and-forget** — không await, không unwrap, `.catch(() => {})` → log không bao giờ làm hỏng bài thi.

### `POST /exams/attempts/{uuid}/proctor-event` `{ "eventType": "TAB_HIDDEN" }` (ROLE_STUDENT) → `ApiResponse<Void>` (không có result)
Service `recordProctorEvent`:
1. Không tìm thấy lượt → **return im lặng** (khác answer/submit ném 404).
2. Lượt người khác → 403/11007 (chặn **vu khống** bạn).
3. Lượt không IN_PROGRESS → return (cứu trường hợp `exitFullscreen` sau khi nộp bắn FULLSCREEN_EXIT).
4. `switch` (Java 14 `->`): TAB_HIDDEN / FULLSCREEN_EXIT tăng cột đếm; COPY/PASTE chỉ ghi log.
5. INSERT `exam_proctor_events`, `occurredAt` = **giờ server** (`@PrePersist`, request không có field thời gian).
- Cột đếm trong `exam_attempts` = **phi chuẩn hoá có chủ ý** để dashboard đọc 1 dòng/lượt, không COUNT bảng log.
- Bài thi **không bị gì** (không khoá, không trừ điểm) — chỉ ghi nhận.

### Dashboard: `GET /exams/{examUuid}/attempts` (ROLE_INSTRUCTOR)
`findExamByUuid` (404/11004) → `requireOwnedCourse` (403/5004) → `findByExam_Id` (mọi lượt, mọi status) → `toAttemptSummary` → `{ studentUsername, studentFullName, status, scorePercent, passed, tabHiddenCount, fullscreenExitCount, submittedAt }`.
FE `ExamAttemptsDashboard` (nút **Attempts**): bảng Student / Status / Score (xanh/đỏ) / Suspicious activity (⚠ cam nếu > 0) / Submitted. Comment: **chỉ hiển thị, giảng viên tự quyết, không tự huỷ bài**.

### Câu hỏi khó: "tắt JS / dùng điện thoại thứ 2 thì sao?"
Không chặn được — sự kiện do trình duyệt học viên tự báo → log là **tín hiệu**, không phải **bằng chứng** → không tự huỷ bài (tránh oan khi rớt mạng, popup hệ thống). Cơ chế không vượt được nằm ở **server**.
> "Chống gian lận 2 tầng: tầng server không vượt được (thời gian, đề ngẫu nhiên, xáo đáp án, làm tuần tự); tầng client là log hành vi để răn đe và giúp giảng viên phát hiện. Em cố ý không tự huỷ bài vì dữ liệu client có thể sai. Udemy không có cả hai tầng."

### Điểm yếu
- ⚠️ `exam_proctor_events` **ghi mà không ai đọc** (repository rỗng) → copy/paste không hiện ở đâu, không xem được timeline. Sửa: endpoint events hoặc thêm cột đếm.
- ⚠️ **Lost update**: chuyển tab khi fullscreen bắn 2 sự kiện cùng lúc; Hibernate UPDATE **mọi cột** → request sau ghi đè số đếm của request trước → (0,1) thay vì (1,1). Sửa: `UPDATE ... SET x = x + 1` (`@Modifying @Query`) hoặc `@DynamicUpdate` + `@Version`.
- `visibilitychange` không bắt chia đôi màn hình / màn hình thứ 2.
- Trình duyệt từ chối fullscreen lúc Start → không bao giờ có FULLSCREEN_EXIT, không ghi nhận.
- Không rate limit proctor-event.
- Dashboard N+1 (`users` LAZY) → `@EntityGraph`. `key={i}`.

---

## Hỏi đáp thêm

### Cái gì quyết định chỉ có 2 loại MIDTERM / FINAL?
| Tầng | Code | Vai trò |
|---|---|---|
| **Java enum** | `enums/ExamType { MIDTERM, FINAL }` | **nguồn gốc**: chỉ 2 loại |
| Request | `ExamCreateRequest.type` kiểu `ExamType` | `"QUIZ"` bị Jackson từ chối (có thể 500) |
| Entity | `@Enumerated(EnumType.STRING)` | lưu tên ("MIDTERM"), không lưu số thứ tự (ORDINAL chèn enum giữa → lệch dữ liệu) |
| DB | `type VARCHAR(20)` | **không chặn** (không có CHECK) |
| FE | `["MIDTERM","FINAL"].map` | giao diện 2 dòng |
Thêm loại mới: sửa enum Java + type TS + mảng FE, **không cần migration**.

### Cái gì quyết định mỗi khoá chỉ 1 Midterm + 1 Final?
| Tầng | Code | Vai trò |
|---|---|---|
| Service | `findByCourse_IdAndType(...).orElseGet(...)` | gửi lại cùng loại → **sửa** đề cũ (trường hợp thường) |
| DB | `UNIQUE (course_id, type)` | chặn **race** 2 request cùng lúc (request sau → `DataIntegrityViolationException` → 500, hiếm, dữ liệu vẫn đúng) |
| FE | Create / Edit theo `exams.find(type)` | không có nút thêm đề |

---

## 📌 Bảng demo: 5 cơ chế chống gian lận và code ở đâu
| # | Cơ chế | Tầng | Code chính |
|---|---|---|---|
| 1 | Giờ do server | Server | `start`: `expiresAt = now + timeLimit` (`updatable=false`) · `answer` 4d `now.isAfter(expiresAt)` · job `autoSubmitExpiredAttempts` `@Scheduled(60000)` |
| 2 | Rút đề ngẫu nhiên | Server | `start` đoạn 4: copy ngân hàng → `Collections.shuffle` → `subList` |
| 3 | Xáo đáp án | Server | `start` đoạn 5: `shuffledIndices` + `indexOf(correctGốc)` · bản chụp V9 |
| 4 | Từng câu, không quay lại | Server | `answer`: request không có questionId, `findFirst...SelectedOptionIndexIsNull...OrderByOrderIndexAsc` |
| 5 | Log hành vi | Client → Server | FE 4 listener + `recordProctorEvent` + `ExamAttemptsDashboard` |
Thêm: không lộ đáp án (`toQuestionView`, submit chỉ trả tổng điểm) · giới hạn lượt (`countBy...StatusIn`) · 1 lượt dở tại 1 thời điểm (`existsBy...IN_PROGRESS`).

**Kịch bản demo gợi ý:** giảng viên tạo đề (ngân hàng > số câu rút) → 2 tài khoản học viên Start → cho thầy thấy **đề khác nhau + đáp án xáo khác nhau** → làm 1 câu, thử bấm Back (không quay lại được) → chuyển tab / Esc → nộp → mở **Attempts** của giảng viên thấy ⚠ → nói câu "2 tầng".
