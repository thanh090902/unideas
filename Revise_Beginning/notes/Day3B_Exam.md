# Day 3B — Exam engine: thi giữa kỳ/cuối kỳ có chống gian lận

> Commit gốc: `7ddc9bf` (exam engine) + `607c517` (fix load ngân hàng câu hỏi khi sửa đề).
> Migration: `V8__course_exam.sql`, `V9__exam_attempt_question_snapshot.sql`.
> Package: `src/main/java/com/ThanhT/Final_project/`. Chỉ lấy backend (frontend chép sau cùng).
> `d32b7af` (bump CI actions) **không liên quan practice** — đó là hạ tầng CI của repo chính
> (`.github/workflows/ci.yml`), đã áp dụng thẳng vào `main` từ lâu (hiện đang dùng đúng
> `checkout@v5`/`setup-java@v6`), không có gì để làm lại ở đây.

## 1. Khác gì với lecture quiz (Day 3A)

| | Lecture quiz (3A) | Exam (3B) |
|---|---|---|
| Phạm vi | 1 video | 1 khoá học, loại MIDTERM/FINAL (`ExamType`) |
| Số câu hỏi | Tất cả câu đều làm | **Rút ngẫu nhiên** `questionsPerAttempt` câu từ ngân hàng |
| Thứ tự đáp án | Giữ nguyên | **Xáo trộn riêng từng lượt làm** |
| Giới hạn thời gian | Không | Có (`timeLimitMinutes`), server tự nộp khi hết giờ |
| Số lần làm | Không giới hạn | `maxAttempts`, đếm lượt đã SUBMITTED/AUTO_SUBMITTED |
| Giám sát gian lận | Không | Ghi nhận chuyển tab / thoát fullscreen / copy-paste |
| Nộp bài | Nộp 1 lần, chấm ngay | Trả lời **từng câu một** (giống thi thật), nộp cuối hoặc tự động |

---

## 2. Model dữ liệu (`V8`, sửa bởi `V9`)

```
courses
 └── course_exams (course_id, type UNIQUE theo course — 1 khoá chỉ có 1 MIDTERM + 1 FINAL)
      ├── exam_question_bank      (ngân hàng câu hỏi SỐNG — giảng viên sửa/xoá tự do)
      └── exam_attempts (user, status, started_at, expires_at, score_percent, passed,
                          tab_hidden_count, fullscreen_exit_count)
           └── exam_attempt_questions  (SNAPSHOT — xem mục 3, không FK tới exam_question_bank)
                └── exam_proctor_events (event_type, occurred_at)
```

📂 `entities/assessment/{CourseExamEntity,ExamQuestionEntity,ExamAttemptEntity,ExamAttemptQuestionEntity,ExamProctorEventEntity}` ·
`enums/{ExamType,ExamAttemptStatus,ProctorEventType}` · `controller/ExamController.java` ·
`service/implementation/ExamServiceImpl.java`

### Vì sao `exam_attempt_questions` **chụp hẳn nội dung** thay vì giữ FK (bug fix `V9`)
Thiết kế ban đầu (`V8`) chỉ lưu `question_id` (trỏ `exam_question_bank`) + `shuffled_option_order`
(thứ tự đã xáo, suy ra từ ngân hàng gốc). **Vấn đề:** ngân hàng câu hỏi là dữ liệu **sống** — giảng
viên có thể sửa/xoá câu hỏi bất cứ lúc nào (`createOrUpdate()` luôn `clear()` rồi tạo lại toàn bộ).
Nếu giữ FK sống:
1. Xoá câu hỏi sau khi đã có người làm bài → **vỡ ràng buộc khoá ngoại**.
2. Sửa nội dung câu hỏi sau khi bài đã nộp → điểm của bài **đã chấm trước đó** bị tính lại theo nội
   dung **mới**, sai lệch với thực tế lúc thí sinh làm bài.

`V9` đổi sang chụp hẳn `question_text` + `options` (đã xáo) + `correct_option_index` (đã quy đổi
theo vị trí mới) ngay lúc `start()` — độc lập hoàn toàn với ngân hàng gốc. Giảng viên sửa/xoá câu hỏi
tự do, không ảnh hưởng gì tới lịch sử các lượt đã làm.

---

## 3. Flow làm bài — 4 bước, mỗi bước chống 1 kiểu gian lận

### Bước 1 — `POST /courses/{uuid}/exams` (giảng viên) — tạo/sửa đề
Validate `correctOptionIndex < options.size()` và `questionsPerAttempt <= questions.size()`
(`EXAM_NOT_ENOUGH_QUESTIONS`) **trước khi** rút ngẫu nhiên ở bước 2, tránh lỗi runtime lúc sinh viên
bắt đầu thi. `findByCourse_IdAndType` → có thì sửa (upsert), giống pattern quiz.

**Bug đã fix (`607c517`):** nút Edit trên FE trước đó chỉ load các field top-level (time limit,
passing score...), **danh sách câu hỏi luôn trống** → sửa đề nghĩa là gõ lại cả ngân hàng từ đầu.
Fix: thêm `GET /exams/{id}` (`getForEdit`, chỉ giảng viên sở hữu) trả **cả đáp án đúng** qua
`ExamDetailResponse`/`ExamQuestionBankItemResponse` — an toàn vì chỉ chủ đề thi gọi được, khác hẳn
endpoint phía học viên (`ExamQuestionViewResponse` không bao giờ kèm đáp án đúng trước khi nộp bài).

### Bước 2 — `POST /exams/{id}/start` — chống "thấy trước đề"
- Check: đã ghi danh (`NOT_ENROLLED`) · không có lượt đang làm dở (`EXAM_ATTEMPT_IN_PROGRESS`) · chưa
  hết lượt (`EXAM_MAX_ATTEMPTS_REACHED`, chỉ đếm SUBMITTED/AUTO_SUBMITTED — lượt đang dở không tính).
- **Rút ngẫu nhiên** `questionsPerAttempt` câu từ `bank` (`Collections.shuffle`) → mỗi lượt làm nhận
  bộ câu hỏi khác nhau, 2 học viên ngồi cạnh khó quay cóp giống hệt nhau.
- **Mỗi câu cũng xáo lại thứ tự đáp án riêng** (`shuffledIndices`) rồi ghi chụp vào
  `exam_attempt_questions` (mục 2) — kể cả 2 học viên trùng câu hỏi, vị trí đáp án đúng khác nhau.
- `expiresAt = now + timeLimitMinutes` — **server tính, không tin thời gian client gửi lên**.

### Bước 3 — `POST /exams/attempts/{id}/answer` — trả lời từng câu
Khác lecture quiz (nộp hết 1 lần): exam trả **đúng 1 câu hiện tại chưa trả lời**
(`findFirstBy...SelectedOptionIndexIsNullOrderByOrderIndexAsc`) mỗi lần gọi — mô phỏng giao diện thi
thật "1 câu/màn hình", không thể sửa câu đã qua. Mỗi lần gọi đều check lại `expiresAt` → quá giờ thì
`EXAM_ATTEMPT_EXPIRED` ngay cả khi mới trả lời xong câu cuối, chưa kịp bấm nộp.

### Bước 4 — Nộp bài — 2 đường, cùng 1 hàm chấm (`gradeAttempt`)
- **Chủ động**: `POST /exams/attempts/{id}/submit` — idempotent, gọi lại không chấm lại.
- **Tự động khi hết giờ**: `@Scheduled(fixedRate = 60000) autoSubmitExpiredAttempts()` quét mỗi phút
  các attempt `IN_PROGRESS` đã quá `expiresAt` → tự chấm với **những câu đã trả lời tới lúc đó**
  (`countCorrect` chỉ đếm câu có `selectedOptionIndex != null`). Lý do cần job này: client đóng tab/mất
  mạng giữa chừng sẽ **không bao giờ tự gọi submit** — nếu không có job, attempt kẹt mãi ở
  `IN_PROGRESS`, tính vào "lượt đang làm dở" và chặn học viên bắt đầu lượt mới vĩnh viễn.
  → Cần `@EnableScheduling` ở `FinalProjectApplication` (trước đó app chưa dùng `@Scheduled` nên
  chưa bật).

### Giám sát hành vi khả nghi — `POST /exams/attempts/{id}/proctor-events`
Fire-and-forget, **không chặn bài làm** — chỉ ghi lại: chuyển tab (`tabHiddenCount`), thoát toàn màn
hình (`fullscreenExitCount`, đếm riêng từng loại trên chính `exam_attempts`), copy/paste (chỉ log vào
`exam_proctor_events`, không có cột đếm riêng). Mục đích: **cho giảng viên xem** ở dashboard
(`GET /exams/{id}/attempts`), không tự động huỷ bài — quyết định cuối vẫn là con người.

---

## 4. ErrorCode mới (nối tiếp dải `11000` = quiz/exam từ Day 3A)

`11004 EXAM_NOT_FOUND` · `11005 EXAM_NOT_ENOUGH_QUESTIONS` · `11006 EXAM_ATTEMPT_NOT_FOUND` ·
`11007 EXAM_ATTEMPT_ACCESS_DENIED` · `11008 EXAM_ATTEMPT_IN_PROGRESS` · `11009 EXAM_MAX_ATTEMPTS_REACHED` ·
`11010 EXAM_ATTEMPT_NOT_IN_PROGRESS` · `11011 EXAM_ATTEMPT_EXPIRED` · `11012 EXAM_ALL_QUESTIONS_ANSWERED`.

## 5. Test (`ExamServiceImplTest`, 17 case)

- Tạo đề: `questionsPerAttempt` > tổng số câu → `EXAM_NOT_ENOUGH_QUESTIONS`; `correctOptionIndex`
  vượt quá số lựa chọn → lỗi; upsert đúng theo `(course, type)`.
- `start()`: chặn khi đã có lượt `IN_PROGRESS`; chặn khi hết `maxAttempts`; rút đúng số câu yêu cầu;
  chưa ghi danh → `NOT_ENROLLED`.
- `answer()`: trả lời đúng tuần tự từng câu một; hết giờ → `EXAM_ATTEMPT_EXPIRED`; trả lời hết rồi gọi
  tiếp → `EXAM_ALL_QUESTIONS_ANSWERED`.
- `submit()`: idempotent (gọi 2 lần không chấm lại, điểm không đổi); tính điểm đúng theo số câu đúng.
- `autoSubmitExpiredAttempts()`: attempt quá giờ tự chuyển `AUTO_SUBMITTED` kèm điểm tính trên câu đã
  trả lời; attempt chưa hết giờ không bị đụng tới.
- `recordProctorEvent()`: tăng đúng cột đếm theo loại event; bỏ qua nếu attempt không còn `IN_PROGRESS`;
  chặn ghi event hộ người khác (`EXAM_ATTEMPT_ACCESS_DENIED`).
- `getForEdit()`: trả về đầy đủ ngân hàng câu hỏi kèm đáp án đúng (bug fix `607c517`); chặn giảng
  viên không sở hữu khoá học.

## 6. Câu trả lời ngắn khi bảo vệ

- **Vì sao mỗi lượt thi rút ngẫu nhiên câu hỏi thay vì cố định?** — Giảm khả năng 2 thí sinh làm cùng
  1 bộ đề y hệt để trao đổi đáp án; ngân hàng càng lớn, 2 lượt trùng hoàn toàn càng hiếm.
- **Thời gian làm bài ai tính, client hay server?** — Server, lúc `start()` tính sẵn `expiresAt`;
  mọi thao tác sau (trả lời, nộp) đều so với mốc này trên server, không tin bất kỳ giá trị thời gian
  nào client gửi lên.
- **Vì sao đổi từ giữ FK sang chụp hẳn nội dung câu hỏi?** — Ngân hàng câu hỏi là dữ liệu sống, giảng
  viên sửa/xoá tự do; nếu giữ FK, sửa câu hỏi sau khi có người đã nộp bài sẽ làm **sai lệch điểm của
  bài đã chấm trước đó** theo nội dung mới — chụp hẳn lúc bắt đầu làm bài tách hoàn toàn lịch sử chấm
  điểm khỏi trạng thái hiện tại của ngân hàng.
- **Mất mạng giữa bài thi thì sao?** — Job `@Scheduled` quét mỗi phút, tự nộp hộ với các câu đã trả
  lời tới thời điểm đó khi hết giờ — không để attempt kẹt `IN_PROGRESS` mãi, vì nó sẽ chặn thí sinh
  bắt đầu lượt làm mới.
- **Phát hiện gian lận bằng cách nào, có tự huỷ bài không?** — Chỉ ghi lại chuyển tab/thoát fullscreen/
  copy-paste cho giảng viên xem ở dashboard, không tự động can thiệp — quyết định huỷ bài là của con
  người, tránh false positive (vd: mất mạng tự thoát fullscreen).
- **Lộ đáp án đúng cho ai?** — `ExamQuestionViewResponse` (phía học viên, lúc đang làm bài) không bao
  giờ có `correctOptionIndex`; chỉ `ExamQuestionBankItemResponse` (phía giảng viên sửa đề, đã check
  quyền sở hữu khoá học) mới có.
