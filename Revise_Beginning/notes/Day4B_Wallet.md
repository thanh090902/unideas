# Day 4B — Liên kết ví MetaMask + đăng nhập bằng ví (SIWE)

> Commit gốc: `902585b` (Add wallet linking + web3 login (SIWE), Week 2 Days 11-12). Chỉ lấy phần
> **backend** — Revise_Beginning chưa có frontend nên bỏ `/profile` page + Navbar của bản gốc.
> Package: `src/main/java/com/ThanhT/Final_project/`. Migration: `V10__wallet_certificate.sql`.

## 1. Mục tiêu

Cho phép học viên **liên kết ví MetaMask** với tài khoản đã có (đăng nhập bằng password như bình
thường), sau đó có thể **đăng nhập thẳng bằng ví** (không cần username/password) cho những lần sau.
Đây cũng là bước chuẩn bị cho Day 4C: khi hoàn thành khoá học, backend cần biết địa chỉ ví nào để
mint chứng chỉ NFT vào.

Cơ chế xác thực dùng chuẩn **SIWE-style (Sign-In with Ethereum)**: không cần password, không cần
backend lưu gì bí mật phía ví — chỉ cần chứng minh "tôi sở hữu private key của địa chỉ này" bằng
cách ký 1 message do backend cấp.

## 2. Bảng `wallets` và `certificates` (V10)

```
wallets                                    certificates (tạo sẵn khung cho Day 4C)
├── id                                     ├── id, uuid (unique)
├── user_id (1-1 với users, unique)        ├── user_id, course_id (unique theo cặp)
├── address (unique, 42 ký tự)             ├── status (PENDING_WALLET/PENDING_MINT/MINTED/FAILED)
├── nonce (challenge hiện tại)             ├── wallet_address, token_id, contract_address, chain_id
├── nonce_expires_at                       ├── tx_hash, metadata_uri, minted_at
└── verified_at
```

- `certificates` chưa có entity/repository Java tương ứng ở Day 4B — Hibernate `ddl-auto=validate`
  không báo lỗi với bảng chưa map, nên tạo bảng này sớm (đúng nhóm migration theo lộ trình gốc) mà
  không phá vỡ gì. Entity thật sẽ viết ở Day 4C.
- 1 user tối đa 1 ví trong MVP này (`user_id UNIQUE`).

## 3. 5 endpoint mới (`AuthenticationController`)

| Method | Path | Auth | Mục đích |
|---|---|---|---|
| GET | `/auth/wallet/me` | Cần JWT | Xem trạng thái ví của tài khoản đang đăng nhập |
| POST | `/auth/wallet/link/nonce` | Cần JWT | Xin 1 nonce để **liên kết** ví của mình |
| POST | `/auth/wallet/link/verify` | Cần JWT | Gửi chữ ký lên để xác nhận liên kết |
| POST | `/auth/web3/nonce` | **Công khai** | Xin 1 nonce để **đăng nhập bằng ví** (ví phải đã liên kết + verify trước đó) |
| POST | `/auth/web3/verify` | **Công khai** | Gửi chữ ký lên, nhận về `accessToken`/`refreshToken` |

`/auth/web3/nonce` và `/auth/web3/verify` được thêm vào danh sách `PUBLIC` trong `SecurityConfig` —
đúng, vì đây là **thay thế cho login**, người dùng chưa có JWT khi gọi 2 API này.

## 4. Luồng nonce → ký → verify

**Liên kết ví (đã đăng nhập):**
1. Client gọi `POST /wallet/link/nonce` kèm `walletAddress` → backend sinh `nonce` ngẫu nhiên, lưu
   vào `wallets` (tạo mới nếu chưa có), hết hạn sau **5 phút**, trả về `message` (văn bản người dùng
   sẽ thấy khi ký trong MetaMask).
2. Client đưa `message` cho ví ký bằng `personal_sign` (MetaMask tự thêm tiền tố
   `"\x19Ethereum Signed Message:\n<độ dài>"` trước khi ký — chuẩn này tồn tại để **không thể lừa
   người dùng ký nhầm 1 giao dịch thật** dưới vỏ bọc "ký để đăng nhập").
3. Client gửi chữ ký lên `POST /wallet/link/verify`. Backend:
   - Lấy lại đúng `message` đã cấp (ghép từ `address` + `nonce` đang lưu).
   - Dùng `Sign.signedPrefixedMessageToKey()` (web3j) để **ecrecover**: từ (message, r, s, v) khôi
     phục ra public key → tính ra address. So khớp với `wallet.address` đã lưu.
   - Khớp → đánh dấu `verifiedAt`, **xoay nonce** (sinh nonce mới + set hạn về `null`) để chữ ký vừa
     dùng không thể dùng lại (chống **replay attack**).

**Đăng nhập bằng ví (public, không cần JWT):**
1. `POST /web3/nonce` — chỉ chấp nhận địa chỉ **đã verify** trước đó (`requireVerifiedWallet`), nếu
   không trả `WALLET_NOT_FOUND` (không tiết lộ "địa chỉ này có tồn tại trong hệ thống nhưng chưa
   verify" để tránh dò thông tin).
2. Ký message y hệt cơ chế trên.
3. `POST /web3/verify` — verify đúng chữ ký xong, xoay nonce, cập nhật `lastLoginAt`, phát hành
   `accessToken` + `refreshToken` **y hệt luồng login thường**.

## 5. Vì sao phải có nonce + xoay nonce (chống replay)

Nếu ký 1 message cố định (không có phần ngẫu nhiên), ai chặn được chữ ký 1 lần là dùng lại được mãi
mãi — chữ ký ECDSA với cùng 1 message luôn cho ra cùng 1 kết quả, không có khái niệm "hết hạn" tự
nhiên như JWT. Giải pháp: mỗi lần cần xác thực, backend phát 1 `nonce` **dùng đúng 1 lần**, nhúng
vào message. Verify xong, nonce bị "đốt" (xoay sang giá trị mới + hạn `null`) nên chữ ký cũ không
còn khớp message nào có thể verify được nữa.

## 6. `personal_sign` và ecrecover (giải thích kỹ thuật)

- MetaMask ký theo chuẩn `personal_sign`: trước khi ký, nó biến đổi message thành
  `"\x19Ethereum Signed Message:\n" + <độ dài message> + <message gốc>` rồi mới hash (Keccak256) và
  ký — tiền tố này đảm bảo chữ ký không thể bị nhầm lẫn với chữ ký của 1 giao dịch blockchain thật.
- Chữ ký ECDSA gồm `(r, s, v)` — `v` (27/28) cho biết nhánh nào của đường cong dùng để khôi phục.
  Thuật toán `ecrecover` tính ngược từ `(message hash, r, s, v)` ra **public key**, rồi hash
  Keccak256 public key đó, lấy 20 byte cuối → ra **address**.
  Backend so khớp address khôi phục được với address client khai báo — khớp nghĩa là người ký chắc
  chắn sở hữu private key tương ứng (không ai giả mạo được vì không có private key sẽ không tạo ra
  được chữ ký khớp).

## 7. ErrorCode mới (domain AUTH 3000)

| Code | Tên | HTTP | Khi nào |
|---|---|---|---|
| 3003 | `WALLET_ALREADY_LINKED` | 400 | Địa chỉ ví đã thuộc về tài khoản khác |
| 3004 | `WALLET_NONCE_NOT_FOUND` | 400 | Verify khi chưa từng xin nonce (chưa có bản ghi ví) |
| 3005 | `WALLET_NONCE_EXPIRED` | 400 | Nonce hết hạn (quá 5 phút) hoặc đã bị xoay (đã dùng) |
| 3006 | `WALLET_INVALID_SIGNATURE` | 400 | Chữ ký không khớp địa chỉ (sai key, hoặc bị sửa 1 ký tự) |
| 3007 | `WALLET_NOT_FOUND` | 404 | Đăng nhập bằng ví chưa từng liên kết, hoặc đã liên kết nhưng chưa verify |

## 8. Test (`WalletAuthServiceImplTest`, 11 case)

Dùng **private key ngẫu nhiên thật** (`Keys.createEcKeyPair`) để ký bằng web3j trong test, không
mock chữ ký — đảm bảo test kiểm tra đúng logic `ecrecover`, không chỉ giả lập kết quả:

- `getMyWallet`: chưa liên kết → `address=null, verified=false`; đã liên kết → đúng address + flag.
- `requestLinkNonce`: địa chỉ đã thuộc user khác → `WALLET_ALREADY_LINKED`; happy path tạo nonce mới.
- `verifyLink`: chưa từng xin nonce → `WALLET_NONCE_NOT_FOUND`; nonce hết hạn → `WALLET_NONCE_EXPIRED`;
  ký bằng key khác (giả mạo) → `WALLET_INVALID_SIGNATURE`, `verifiedAt` vẫn `null`; ký đúng → verify
  thành công, nonce đã xoay (khác giá trị cũ), `nonceExpiresAt = null`.
- `requestWeb3Nonce`: địa chỉ chưa từng liên kết → `WALLET_NOT_FOUND`; đã liên kết nhưng chưa verify
  → cũng `WALLET_NOT_FOUND` (không phân biệt 2 trường hợp này ra ngoài, tránh dò thông tin).
- `verifyWeb3Login`: happy path trả về `AuthResponse` với `accessToken`/`refreshToken` hợp lệ.

Kết quả: **95/95 test pass** (11 test mới), migration V10 áp dụng đúng (bảng `wallets` +
`certificates` đã kiểm tra cấu trúc qua `\d wallets` / `\d certificates`).

## 9. Thử thật end-to-end (Postman + MetaMask console)

Thêm 7 request mới vào `postman/ReviseBeginning.postman_collection.json` (#10–#15, giữ đúng style
request cũ — `pm.test`, lưu token qua `pm.environment.set`):

1. `10 - Login` (lấy lại accessToken cho tài khoản student).
2. `11 - Wallet Link: Request Nonce` → log ra `message` cần ký.
3. Ký `message` bằng ví "Unideas Student" qua console trình duyệt (`personal_sign`).
4. `12 - Wallet Link: Verify Signature` (dán chữ ký vào biến `walletSignature`).
5. `13 - Wallet: Get My Status` → xác nhận `verified: true`.
6. `14 - Web3 Login: Request Nonce` (public) → log `message` mới cần ký lại (nonce đã xoay).
7. `15 - Web3 Login: Verify Signature` (public) → nhận `accessToken`/`refreshToken` mới.

Các ca lỗi đã thử và kết quả:

| Ca lỗi | Kết quả mong đợi |
|---|---|
| Dùng lại chữ ký cũ (sau khi đã verify 1 lần) | `WALLET_NONCE_EXPIRED` — nonce đã bị xoay, message cũ không còn khớp nonce hiện tại nữa |
| Sửa 1 ký tự trong chữ ký | `WALLET_INVALID_SIGNATURE` — ecrecover ra địa chỉ khác hẳn |
| Liên kết cùng 1 địa chỉ từ tài khoản thứ hai | `WALLET_ALREADY_LINKED` |
| Chờ quá 5 phút rồi mới verify | `WALLET_NONCE_EXPIRED` |

## 10. Quyết định thiết kế

- **1 user – 1 ví** (MVP): đơn giản hoá, không cho nhiều ví/user vì roadmap không yêu cầu.
- **Nonce lưu trong chính bảng `wallets`** thay vì bảng/cache riêng: đơn giản, không cần Redis — tần
  suất liên kết ví rất thấp (1 lần/user), không đáng lo về hiệu năng.
- **`requireVerifiedWallet` không phân biệt "chưa liên kết" vs "liên kết nhưng chưa verify"**: cả 2
  đều trả `WALLET_NOT_FOUND` — tránh lộ thông tin "địa chỉ này đã có ai đăng ký trong hệ thống".
- **Không tạo endpoint "unlink ví"**: ngoài phạm vi roadmap, có thể bổ sung sau nếu cần.
- **`certificates` table tạo trước, chưa có entity**: khớp đúng cách nhóm migration theo plan gốc,
  không phải sai sót — Flyway quản lý theo migration file, không phải theo entity Java.
- **Bỏ qua TODO mint-retry (Day 4C)**: giữ nguyên comment TODO trong code, chưa implement logic gọi
  `CertificateService` vì service đó chưa tồn tại — tránh tạo phụ thuộc vào thứ chưa được xây.

## 11. Hỏi đáp khi bảo vệ đồ án

**Q: Vì sao không dùng session/cookie để lưu trạng thái "đã ký" mà phải xoay nonce mỗi lần?**
A: Hệ thống dùng JWT stateless hoàn toàn (không session) — nonce trong DB là cách duy nhất để chống
replay mà không cần thêm hạ tầng (Redis, session store).

**Q: Tại sao đăng nhập bằng ví vẫn trả JWT, không trả 1 loại token khác?**
A: Để tái dùng toàn bộ hạ tầng JWT/`@PreAuthorize`/`CurrentUserProvider` đã có — client không cần
biết họ đăng nhập bằng password hay bằng ví, token nhận về giống hệt nhau.

**Q: Vì sao verify chữ ký nằm trong `@Transactional` dù không có nhiều câu lệnh DB?**
A: Đảm bảo việc đọc `wallet` + cập nhật `verifiedAt`/nonce + lưu lại diễn ra trong cùng 1 transaction,
tránh race condition nếu 2 request verify chạy gần như đồng thời.
