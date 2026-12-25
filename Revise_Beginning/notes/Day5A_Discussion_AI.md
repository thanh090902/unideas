# Day 5A — Thảo luận khoá học + AI kiểm duyệt nội dung (FastAPI + Groq)

> Làm lại **một phần** commit gốc `3f56b8a` (Add Week 3: course discussion with AI moderation,
> urgency detection & realtime alerts), cộng 2 bản fix bug AI `2801cb2` và `06b73e8`. Chỉ lấy
> **backend + ai-service**, bỏ toàn bộ frontend (Revise_Beginning chưa có frontend). **Chưa làm**
> ở 5A: tạo `UrgencyEscalationEntity`, RabbitMQ urgency, WebSocket/STOMP, SLA job, email — để dành
> Day 5B. Migration `V11` vẫn tạo sẵn bảng `urgency_escalations` (đúng nhóm migration theo lộ trình
> gốc), nhưng chưa có entity/service Java nào dùng tới nó.

## 1. Mục tiêu

Học viên đăng bài hỏi/thảo luận quanh 1 khoá học → nội dung được **AI kiểm duyệt tự động** (duyệt/
chặn) trước khi hiển thị công khai → giảng viên/admin có thể **ghi đè** quyết định của AI nếu sai.

## 2. Vì sao tách AI ra 1 service Python riêng thay vì gọi Groq thẳng từ Java

- **Ngôn ngữ phù hợp hệ sinh thái AI**: SDK Groq chính thức, các thư viện xử lý văn bản/AI hầu hết
  mạnh nhất ở Python. Viết bằng Java vẫn được nhưng phải tự quản lý nhiều hơn.
- **Tách rủi ro hạ tầng**: nếu Groq đổi API/ngừng hỗ trợ model (đã xảy ra thật — xem mục 6), chỉ cần
  sửa 1 service nhỏ, không đụng vào core business logic Java.
- **Dễ scale/deploy độc lập**: ai-service có thể deploy riêng (Render/Railway), scale lên xuống theo
  tải AI mà không ảnh hưởng backend chính.
- **Giao tiếp qua HTTP REST đơn giản** (`RestClient` của Spring, không cần SDK/dependency Groq bên
  Java) — AI service chỉ là 1 "hộp đen" nhận text, trả JSON.

## 3. Prompt gửi LLM trông như thế nào, đọc kết quả ra sao

**`/moderate`** — chỉ hỏi 1 từ duy nhất, không cần JSON phức tạp:
```
You are a content moderator for an online course discussion forum.
Task: classify the text as 'Toxic' or 'Safe'.
Rules:
- Complaints about course quality, instructor, or platform issues are strictly 'Safe'.
- Constructive criticism and negative feedback are 'Safe'.
- Only profanity, slurs, personal attacks, harassment, and hate speech are 'Toxic'.

Text: '{content}'
Output EXACTLY ONE WORD (Safe or Toxic). Do not output any other text.
```
Backend chỉ cần kiểm tra chuỗi trả về có chứa `"toxic"` hay không (`verdict.contains("toxic")`,
không parse JSON) — đơn giản nhất có thể cho tác vụ nhị phân.

**`/detect-urgency`** — cần nhiều thông tin hơn (lý do, độ tin cậy) nên bắt JSON object mode:
```json
{"is_urgent": true/false, "reason": "...", "confidence": 0.0-1.0}
```
Backend parse bằng `json.loads()` (phía Python) hoặc Jackson (phía Java khi ai-service trả JSON về
cho `AiModerationServiceImpl`) — chú ý field `is_urgent` là snake_case (quy ước Python/Pydantic),
phải map tường minh bằng `@JsonProperty("is_urgent")` sang `isUrgent` (camelCase, quy ước Java).

**Quy tắc chung cho cả 2 prompt**: luôn có ví dụ rõ ràng về ranh giới "safe" (phàn nàn về chất lượng
khoá học KHÔNG phải toxic) — tránh AI quá nhạy, chặn nhầm phản hồi tiêu cực hợp lệ của học viên.

## 4. "Fail-open" là gì, vì sao chọn fail-open thay vì fail-closed

- **Fail-open**: khi AI service lỗi/timeout/down, backend **mặc định cho qua** (`approved` /
  `not-urgent`) thay vì chặn lại.
- **Fail-closed** (ngược lại): khi AI lỗi, backend sẽ **chặn tất cả** cho tới khi sửa được AI.
- **Lý do chọn fail-open**: AI service là 1 dịch vụ phụ trợ (nice-to-have), không phải tính năng cốt
  lõi của diễn đàn. Nếu Groq down mà chọn fail-closed, **toàn bộ học viên không đăng bài được** —
  một sự cố của bên thứ ba (ngoài tầm kiểm soát) làm tê liệt tính năng chính (thảo luận). Fail-open
  giữ cho nghiệp vụ chính luôn hoạt động, đánh đổi lấy rủi ro 1 vài bài độc hại lọt qua tạm thời
  trong lúc AI down (vẫn có lưới an toàn thủ công: giảng viên/admin `PATCH /posts/{id}/moderate`).
- **Đánh đổi**: đây là lựa chọn ưu tiên "tính sẵn sàng" (availability) hơn "độ an toàn tuyệt đối"
  (safety) — phù hợp với bản chất "lọc hỗ trợ", không phải "lớp bảo mật bắt buộc" (khác hẳn, ví dụ,
  việc xác thực chữ ký ở Day 4B — đó bắt buộc phải fail-closed vì là cơ chế bảo mật cốt lõi).

## 5. Bug "đói token" (`2801cb2`) — vì sao cần `max_tokens=150` + `reasoning_effort="low"`

Model ban đầu `llama-3.3-70b-versatile` bị Groq **ngừng hỗ trợ** (`model_not_found`). Đổi sang
`openai/gpt-oss-20b` — nhưng đây là **reasoning model**: trước khi xuất câu trả lời thật sự vào
`message.content`, nó "suy nghĩ" bằng một số token riêng ghi vào `message.reasoning`, và cả 2 phần
đều trừ chung vào ngân sách `max_tokens`.

- Với `max_tokens` cũ (rất nhỏ, gần như mặc định không truyền): **toàn bộ ngân sách bị tiêu hết vào
  phần "suy nghĩ"**, `message.content` trả về **rỗng** → `/moderate` luôn fail-open thành "approved"
  dù nội dung độc hại thật sự → lỗ hổng kiểm duyệt âm thầm, không báo lỗi gì cả (vì đây vẫn là 1
  "thành công" từ góc nhìn try/catch — chỉ là nội dung rỗng).
- **Fix**: `max_tokens=150` (đủ chỗ cho cả suy nghĩ ngắn + câu trả lời 1 từ) + `reasoning_effort=
  "low"` (ép model suy nghĩ ít nhất có thể, dành phần lớn ngân sách cho câu trả lời thật).
- **SDK groq cũ (0.15.0) không hỗ trợ tham số `reasoning_effort`** (gọi sẽ `TypeError`) → phải nâng
  cấp lên `1.7.0`.
- **Bug tái diễn ở `/detect-urgency` (`06b73e8`, phát hiện 17/11)**: endpoint này bị bỏ sót, **không
  truyền `max_tokens` chút nào** → dính đúng lỗi tương tự, fail-open thành "not-urgent" **ngay cả
  khi nội dung thật sự khẩn cấp** (ví dụ nhắc tới tự hại bản thân) — đây là lỗi nghiêm trọng hơn
  nhiều vì hậu quả thực tế (bỏ sót tín hiệu cần giúp đỡ khẩn cấp). Fix: thêm `max_tokens=400` (JSON
  3 trường + câu lý do cần nhiều token hơn 1 từ của `/moderate`).
- **Bài học sư phạm**: đây là lý do vì sao 1 test regression riêng (`test_detect_urgency_passes_
  explicit_max_tokens_to_groq`) được viết thêm — các test khác mock `ask_groq()` nhưng không assert
  `kwargs`, nên không bắt được lỗi "thiếu tham số" này.

## 6. Luồng trạng thái bài viết (`PostStatus`) và quyền ghi đè

```
PENDING (giá trị mặc định trong entity, nhưng KHÔNG dùng tới trong luồng tạo bài thực tế)
   │
   ├─ AI approve → APPROVED (hiển thị công khai ngay)
   └─ AI reject  → REJECTED (ẩn khỏi học viên khác, chỉ tác giả/giảng viên/admin thấy)
         │
         └─ Giảng viên/Admin PATCH /posts/{id}/moderate → APPROVED hoặc REJECTED (ghi đè tay)
```

- `status` lưu lại **kết quả cuối cùng**, không phải "trạng thái chờ duyệt thủ công" — bài viết có
  kết quả **ngay lập tức** sau khi AI chạy xong (đồng bộ), không cần đợi ai duyệt tay.
- Giảng viên **sở hữu khoá học** đó, hoặc **admin** bất kỳ, đều ghi đè được (`PostMapper` không phân
  biệt — logic nằm ở `CoursePostServiceImpl.moderate()`: so `course.getInstructor().getId()` với
  user hiện tại, hoặc role `ADMIN`).
- `isUrgent` **tách biệt hoàn toàn** khỏi `status` — 1 bài có thể vừa `APPROVED` vừa `isUrgent=true`
  (ví dụ chia sẻ thật về khủng hoảng tâm lý, không vi phạm nội quy diễn đàn nhưng cần giảng viên chú
  ý gấp). Day 5A chỉ lưu lại cờ này trên bài viết; việc thông báo giảng viên real-time là Day 5B.

## 7. Ai được đọc/viết thảo luận của 1 khoá học

| Hành động | Ai được phép |
|---|---|
| Đăng bài / xem danh sách bài | Bất kỳ user đã đăng nhập nào (code hiện tại **không kiểm tra ghi danh** — giữ nguyên như bản gốc, không tự ý thêm ràng buộc) |
| Xem **tất cả** trạng thái (kể cả REJECTED) | Giảng viên sở hữu khoá học, hoặc Admin |
| Xem danh sách bài (học viên thường) | Chỉ thấy bài `APPROVED` |
| Ghi đè trạng thái (`PATCH /posts/{id}/moderate`) | Giảng viên sở hữu khoá học, hoặc Admin (`@PreAuthorize` chặn role trước, sau đó service check thêm quyền sở hữu) |
| Thêm/xem bình luận | Bất kỳ user đã đăng nhập nào, không giới hạn thêm |

## 8. Entity, bảng, ErrorCode

- `CoursePostEntity`: `uuid`, `course`, `author`, `content`, `status` (enum `PostStatus`), `isUrgent`
  (Boolean, mặc định `false`), `createdAt`.
- `PostCommentEntity`: `uuid`, `post`, `author`, `content`, `createdAt` — **chưa có** nested reply
  (1 cấp phẳng, nested reply + reaction là commit `2eef548` sau này, không thuộc phạm vi 5A).
- Migration `V11__discussion_urgency.sql`: tạo cả `course_posts`, `post_comments`, **và**
  `urgency_escalations` (bảng rỗng chưa có entity Java — giống cách `certificates` được tạo trước ở
  Day 4B rồi mới có entity ở Day 4C).
- ErrorCode domain `DISCUSSION (12000)`: `POST_NOT_FOUND(12001)`, `POST_MODERATE_NOT_ALLOWED(12002)`.
  (Domain `URGENCY (10000)` cố tình **chưa thêm** — để dành Day 5B.)

## 9. `AiModerationServiceImpl` — gọi ai-service đồng bộ

- Dùng `org.springframework.web.client.RestClient` (có sẵn trong Spring Web, không cần thêm
  dependency) với `SimpleClientHttpRequestFactory` đặt `connectTimeout`/`readTimeout` ngắn
  (`app.ai-service.timeout-seconds`, mặc định 8 giây) — vì đây là lệnh gọi **đồng bộ trong lúc tạo
  bài viết**, không được để 1 lần AI chậm làm học viên chờ quá lâu.
- `try/catch` toàn bộ lệnh gọi — bất kỳ lỗi gì (timeout, connection refused, 500...) đều rơi vào
  nhánh fail-open, log lại nhưng không ném exception ra ngoài.

## 10. Test

**Backend (`CoursePostServiceImplTest` 9 case, `PostCommentServiceImplTest` 4 case):**
- Tạo bài: AI duyệt → `APPROVED`; AI chặn → `REJECTED`; AI báo urgent → `isUrgent=true` (không còn
  assert tạo `UrgencyEscalationEntity` như bản gốc, vì hạ tầng đó chưa tồn tại ở 5A); khoá học không
  tồn tại → `COURSE_NOT_FOUND`.
- Xem danh sách: học viên thường chỉ thấy `APPROVED`; giảng viên sở hữu thấy tất cả.
- Ghi đè: giảng viên sở hữu ghi đè được; người khác bị chặn `POST_MODERATE_NOT_ALLOWED`; bài không
  tồn tại → `POST_NOT_FOUND`.
- Bình luận: tạo/xem bình luận theo đúng thứ tự thời gian; bài viết không tồn tại → `POST_NOT_FOUND`.

**ai-service (`pytest`, 9 case)** — không đổi gì so với bản gốc đã fix, bao gồm cả test regression
chống tái diễn bug "thiếu `max_tokens`" ở `/detect-urgency`.

Kết quả: **123/123 test backend pass** (13 test mới), **9/9 pytest pass**.

## 11. Thử thật end-to-end

Chạy `ai-service` (Python 3.12, virtualenv, `uvicorn app.main:app --port 8000`) + backend
(`SERVER_PORT=8090`), dùng Groq API key thật, test qua curl/Postman với tài khoản `student1` (đã
ghi danh khoá `S3 Test Course`) và `s3testuser` (instructor):

| Kịch bản | Kết quả thực tế |
|---|---|
| Đăng bài bình thường | `APPROVED` |
| Đăng bài công kích giảng viên | `REJECTED` |
| Tắt ai-service, đăng bài bất kỳ | `APPROVED` ngay (fail-open, ~0.02s, không chờ timeout vì bị từ chối kết nối ngay) |
| Giảng viên ghi đè bài bị chặn | `REJECTED → APPROVED` |
| Thêm bình luận vào bài đã duyệt | Thành công, hiển thị đúng thứ tự |
| Gọi `/detect-urgency` thật với nội dung tự hại bản thân | `is_urgent=true`, `confidence=0.99` — xác nhận bug `max_tokens` đã được fix đúng |

## 12. Lưu ý thiết lập Groq (cho người học tự làm lại)

- Tạo tài khoản tại [console.groq.com](https://console.groq.com) → mục **API Keys** → tạo key mới.
- Đặt vào `Revise_Beginning/ai-service/.env` (đã có trong `.gitignore`):
  ```
  GROQ_API_KEY=gsk_...
  ```
- Thêm `env_file=".env"` vào `SettingsConfigDict` trong `config.py` (bổ sung so với bản gốc — bản
  gốc chỉ đọc biến môi trường trực tiếp vì production dùng Render/Railway inject thẳng, không qua
  file `.env`). `python-dotenv` đã có sẵn như dependency bắt buộc của `pydantic-settings`, không cần
  thêm gói mới.
- **Tuyệt đối không dán API key vào chat/terminal in ra** — nếu lỡ dán, coi như key đã lộ, vào lại
  Groq Console **revoke** ngay và tạo key mới.

## 13. Hỏi đáp khi bảo vệ đồ án

**Q: Vì sao không dùng model miễn phí/local (vd Llama chạy tại chỗ) để tránh phụ thuộc dịch vụ ngoài?**
A: Groq cung cấp suy luận nhanh (inference tốc độ cao) với API đơn giản, miễn phí ở mức dùng thử đủ
cho đồ án — chạy model local đòi hỏi tài nguyên GPU/RAM lớn hơn nhiều so với quy mô dự án.

**Q: Fail-open có tạo lỗ hổng bị lợi dụng không (spam liên tục khi biết AI đang down)?**
A: Có, đây là đánh đổi đã biết trước (ghi trong comment code) — lớp phòng thủ thứ 2 là giảng viên/
admin vẫn xem được và ghi đè thủ công bất kỳ lúc nào, không phụ thuộc hoàn toàn vào AI.

**Q: Tại sao `isUrgent` lưu trên `CoursePostEntity` thay vì chỉ lưu trong bảng `urgency_escalations`?**
A: `isUrgent` là **kết quả phân loại** (thuộc về chính bài viết, hiển thị ngay cho người xem danh
sách), còn `urgency_escalations` (Day 5B) là **quy trình xử lý** sau đó (ai được thông báo, SLA bao
lâu, đã xác nhận xử lý chưa) — 2 khái niệm khác nhau, không gộp vào 1 bảng.
