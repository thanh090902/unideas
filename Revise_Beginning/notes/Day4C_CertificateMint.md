# Day 4C — Tự động mint chứng chỉ NFT khi hoàn thành khoá học

> Commit gốc: `e67455e` (Add NFT certificate minting: Days 13-15, Week 2 DoD complete). Chỉ lấy
> phần **backend** — bỏ `/certificates/mine`, `/certificates/verify` page + Navbar của frontend
> (Revise_Beginning chưa có frontend). Package: `src/main/java/com/ThanhT/Final_project/`.
> Không có migration mới — bảng `certificates` đã tạo sẵn từ `V10` ở Day 4B.

## 1. Mục tiêu

Khép lại "Tuần 2 (Web3)": khi học viên đủ điều kiện hoàn thành khoá học, backend **tự động** mint
1 NFT chứng chỉ (contract `UnideasCertificate` đã deploy ở Day 4A) vào ví đã liên kết ở Day 4B —
không cần học viên hay admin bấm nút nào cả.

**Điều kiện cấp chứng chỉ** (theo đúng thiết kế gốc):
- Đã xem hết video (`enrollment.completedAt != null`), **VÀ**
- Nếu khoá học có tạo bài thi **FINAL**, phải có ít nhất 1 lượt thi **pass = true**.
- Khoá học **không** tạo bài FINAL thì chỉ cần điều kiện video — không bị ràng buộc thêm.

## 2. Luồng xử lý (tách rời bằng RabbitMQ)

```
CourseVideoServiceImpl.recordProgress()  ──┐
  (video cuoi cung xem xong)               │
                                            ├──► CertificateService.onCourseCompleted/onFinalExamPassed()
ExamServiceImpl.gradeAttempt()           ──┘         │
  (FINAL exam vua pass)                              │ (dieu kien du + chua co certificate)
                                                      ▼
                                      Tao CertificateEntity (PENDING_MINT)
                                                      │
                                      publishMintRequested(userId, courseId)
                                                      │  certificate.exchange / certificate.mint.requested
                                                      ▼
                                      CertificateMintListener (RabbitMQ consumer)
                                                      │
                                      CertificateService.handleMintRequested()
                                                      │
                                      ┌───────────────┴───────────────┐
                                      │                               │
                          Chua co vi da verify              Da co vi da verify
                                      │                               │
                          status = PENDING_WALLET          mintOnChain() → MINTED / FAILED
```

Tại sao tách qua RabbitMQ thay vì mint ngay trong request xem video? Vì mint on-chain là thao tác
**chậm** (gửi giao dịch + chờ vài chục giây xác nhận block) — nếu làm đồng bộ, request "báo tiến độ
xem video" của học viên sẽ bị treo chờ không liên quan. Tách ra hàng đợi riêng (`certificate.exchange`
/ `q.certificate-mint`), giống hệt pattern `OrderPaidListener` đã dùng cho enrollment sau thanh toán.

## 3. `CertificateStatus` — 4 trạng thái

| Trạng thái | Ý nghĩa |
|---|---|
| `PENDING_WALLET` | Đủ điều kiện nhận chứng chỉ nhưng **học viên chưa liên kết ví nào đã verify** |
| `PENDING_MINT` | Vừa tạo bản ghi, đang chờ worker xử lý (hoặc đang chờ trong hàng đợi) |
| `MINTED` | Mint thành công — có `tokenId`, `txHash`, `metadataUri` |
| `FAILED` | Mint thất bại (lỗi mạng, thiếu cấu hình, giao dịch bị revert...) |

**Tự phục hồi khi vi thiếu**: nếu `handleMintRequested()` thấy chưa có ví verify, nó set
`PENDING_WALLET` rồi dừng — không lặp lại, không lỗi. Khi học viên liên kết ví thành công ở Day 4B
(`WalletAuthServiceImpl.verifyLink()`), dòng cuối gọi `certificateService.retryPendingWalletCertificates(userId)`
— republish lại event mint cho **mọi** certificate đang `PENDING_WALLET` của user đó.

## 4. Vì sao bắt hết lỗi thành `FAILED` thay vì ném exception trong `mintOnChain()`

`CertificateMintListener` là 1 `@RabbitListener`. Nếu để exception thoát ra ngoài, RabbitMQ sẽ
**requeue message liên tục** (không có dead-letter/retry policy riêng được cấu hình) — tạo vòng lặp
CPU vô ích, spam log, có thể làm nghẽn cả hàng đợi cho các message khác. Giải pháp: `try/catch`
toàn bộ `mintOnChain()`, lỗi gì cũng ghi log + chuyển trạng thái `FAILED`, để admin tự `POST
/certificates/{id}/retry-mint` khi đã khắc phục nguyên nhân (ví dụ nạp thêm POL cho ví relayer).

## 5. Chi tiết `mintOnChain()` — gọi smart contract thật

1. Kiểm tra `WEB3_RELAYER_PRIVATE_KEY`/`WEB3_CONTRACT_ADDRESS` đã cấu hình chưa — thiếu thì fail
   có kiểm soát ngay, không để NullPointerException mơ hồ.
2. Build file JSON metadata (tên khoá học, tên học viên, ngày hoàn thành) → ghi lên S3
   (`certificates/{uuid}.json`) bằng `S3Client.putObject()` (khác `S3Presigner` — đây là backend tự
   ghi thẳng, không phải sinh URL cho client tự upload).
3. Lấy presigned GET URL của file đó (TTL **7 ngày**, dài hơn nhiều so với video — vì đây chính là
   giá trị `tokenURI` ghi **vĩnh viễn** trên chain, không phải link phát video ngắn hạn). Hạn chế
   biết trước: URL sẽ hết hạn sau vài ngày — production thật cần IPFS/pinning service, nhưng đủ để
   demo/chấm điểm đồ án.
4. Encode lời gọi hàm `mint(address,string)` bằng `FunctionEncoder` (web3j) — không cần ABI JSON
   runtime, encode trực tiếp bằng `Function`/`TypeReference`.
5. **Tự tính gas thay vì dùng hằng số cố định** (đây là bài học từ bug thật của bản gốc):
   - `web3j.ethGasPrice()` hỏi giá gas **hiện tại** của mạng, nhân đôi để chắc chắn vượt mức tối
     thiểu (mỗi mạng có ngưỡng riêng, hay đổi theo thời gian).
   - `web3j.ethEstimateGas()` ước lượng đúng gas cho **lệnh gọi cụ thể này**, nhân thêm 50% buffer.
   - Tránh dùng `DefaultGasProvider` (gas limit cố định ~4.3 triệu) — quá cao so với mint thực tế
     chỉ tốn ~136k gas, từng khiến ví relayer "tưởng" hết tiền dù chỉ cần rất ít.
6. Gửi giao dịch qua `RawTransactionManager`, chờ receipt bằng `PollingTransactionReceiptProcessor`
   (poll mỗi 3s, tối đa 40 lần ≈ 2 phút).
7. Đọc `tokenId` từ **event `Transfer`** trong log của receipt (không phải từ giá trị trả về của
   hàm `mint()` — giá trị trả về của 1 giao dịch ghi (write) không về được tới backend, chỉ đọc được
   qua sự kiện phát ra trên chain).

## 6. ErrorCode mới (domain CERTIFICATE 9000)

| Code | Tên | HTTP | Khi nào |
|---|---|---|---|
| 9001 | `CERTIFICATE_NOT_FOUND` | 404 | Admin gọi retry-mint với UUID không tồn tại |
| 9002 | `CERTIFICATE_RETRY_NOT_ALLOWED` | 400 | Gọi retry-mint khi certificate không ở trạng thái `FAILED` |

## 7. 3 endpoint (`CertificateController`)

| Method | Path | Quyền | Mục đích |
|---|---|---|---|
| GET | `/certificates/mine` | `ROLE_STUDENT` | Xem danh sách chứng chỉ của chính mình |
| GET | `/certificates/verify?wallet=` | **Công khai** | Tra cứu chứng chỉ đã mint theo địa chỉ ví (ai cũng xem được, dùng để xác minh tính xác thực) |
| POST | `/certificates/{id}/retry-mint` | `ROLE_ADMIN` | Thử mint lại 1 certificate đang `FAILED` |

## 8. Cấu hình mới (`application.properties`)

```
app.web3.rpc-url=${WEB3_RPC_URL:https://polygon-amoy.drpc.org}
app.web3.chain-id=${WEB3_CHAIN_ID:80002}
app.web3.relayer-private-key=${WEB3_RELAYER_PRIVATE_KEY:}
app.web3.contract-address=${WEB3_CONTRACT_ADDRESS:}
app.web3.metadata-presign-get-ttl-minutes=${WEB3_METADATA_PRESIGN_TTL_MINUTES:10080}
```

Thiếu `WEB3_RELAYER_PRIVATE_KEY`/`WEB3_CONTRACT_ADDRESS` **không** làm app crash lúc khởi động — chỉ
thất bại có kiểm soát (certificate chuyển `FAILED`) lúc thực sự có người hoàn thành khoá học và cần
mint. Đây là cùng quy ước xử lý secret với các service khác (xem CLAUDE.md mục 4).

## 9. Test (`CertificateServiceImplTest`, 15 case)

- **Điều kiện cấp chứng chỉ**: chưa hoàn thành video → không tạo gì; có FINAL exam nhưng chưa pass →
  không tạo gì; không có FINAL exam → tạo `PENDING_MINT` + publish event; có FINAL exam đã pass →
  tạo chứng chỉ; đã có certificate rồi (idempotent) → không tạo trùng.
- **`handleMintRequested`**: certificate không tồn tại / đã `MINTED` → bỏ qua, không đọc ví làm gì;
  chưa có ví verify → chuyển `PENDING_WALLET`; có ví nhưng web3j/S3/relayer key chưa cấu hình gì
  trong test → phải thất bại **có kiểm soát** thành `FAILED`, không ném exception ra ngoài (test
  cố tình không mock `web3j`/`s3Client` để xác nhận `try/catch` hoạt động đúng).
- **`retryPendingWalletCertificates`**: chỉ republish đúng các certificate đang `PENDING_WALLET`,
  bỏ qua các cái đã `MINTED`.
- **`retryMint`**: certificate không tồn tại → `CERTIFICATE_NOT_FOUND`; không ở trạng thái `FAILED`
  → `CERTIFICATE_RETRY_NOT_ALLOWED`; đang `FAILED` → republish event thành công.
- **`listMine` / `verifyByWallet`**: map đúng dữ liệu; `verifyByWallet` chỉ trả về certificate đã
  `MINTED` (ẩn các cái đang chờ/thất bại khỏi trang xác minh công khai), địa chỉ ví được chuẩn hoá
  về chữ thường trước khi so sánh.

Kết quả: **110/110 test pass** (15 test mới + cập nhật 3 test cũ: `WalletAuthServiceImplTest`,
`ExamServiceImplTest` — thêm mock `CertificateService`; `CourseVideoServiceImplTest` — thêm
`enrollment.setUser(student)` vì code mới cần `enrollment.getUser().getId()`).

## 10. Quyết định thiết kế

- **Không migration mới**: bảng `certificates` đã được tạo từ `V10__wallet_certificate.sql` ở Day
  4B (tạo trước, chưa có entity — đúng kế hoạch nhóm migration theo lộ trình gốc).
- **Idempotent theo cặp (user, course)**: `certificateRepository.findByUserIdAndCourseId()` kiểm
  tra trước khi tạo mới — học viên xem lại video / thi lại không tạo ra nhiều certificate trùng.
- **`verifyByWallet` chỉ trả về `MINTED`**: certificate đang `PENDING_*`/`FAILED` không hiển thị ở
  trang xác minh công khai — tránh để lộ thông tin nội bộ (ai đang gặp lỗi mint) cho người ngoài.
- **Bỏ qua phần thử mint thật trên Amoy** (có làm ở bản gốc, xác nhận tx thật + tokenId #1): quyết
  định của người học để tiết kiệm thời gian, dựa vào 110 test unit đã đủ phủ logic nghiệp vụ. Phần
  gọi chain thật (`RawTransactionManager`, tính gas động) đã được kiểm tra kỹ bằng cách đọc lại logic
  của bản gốc — bản gốc đã verify sống trên Amoy thật rồi (xem commit message `e67455e`).

## 11. Hỏi đáp khi bảo vệ đồ án

**Q: Vì sao không mint ngay trong transaction xem video, mà phải qua RabbitMQ?**
A: Mint on-chain là thao tác I/O chậm (giây đến vài chục giây chờ block xác nhận) — làm đồng bộ sẽ
khiến API báo tiến độ xem video bị treo chờ không liên quan đến nghiệp vụ chính của nó.

**Q: Nếu ví relayer hết POL giữa chừng thì sao?**
A: Giao dịch sẽ bị từ chối bởi mạng (hoặc ước lượng gas thất bại) → rơi vào nhánh `catch`, certificate
chuyển `FAILED`. Admin nạp thêm POL cho ví relayer rồi gọi `POST /certificates/{id}/retry-mint`.

**Q: tokenId lấy từ đâu nếu `mint()` có khai báo `returns (uint256)`?**
A: Giá trị trả về của 1 hàm **ghi** (không phải `view`) chỉ tồn tại trong quá trình thực thi on-chain
— client gửi giao dịch chỉ nhận lại `txHash`, không nhận lại giá trị trả về trực tiếp. Phải đọc từ
**event** `Transfer(from, to, tokenId)` mà `_safeMint` tự động phát ra, nằm trong log của transaction
receipt.

**Q: Tại sao tự tính gas thay vì dùng giá trị cố định cho đơn giản?**
A: Giá gas thay đổi theo thời gian thực và theo mạng; gas limit cố định quá cao (ví dụ 4.3 triệu cho
lệnh chỉ tốn 136k) làm ví relayer bị "khoá" một lượng POL lớn không cần thiết mỗi lần ước tính số dư
khả dụng, dễ gây hiểu lầm "hết tiền" dù không hề hết.
