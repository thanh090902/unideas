# Day 4A — Smart contract chứng chỉ (ôn chi tiết)

> Nền tảng Web3: xem `Web3_Basics.md`. Ghi chú do Claude Code viết: `Day4A_Contract.md`.
> Contract: `0x7E1918247bCDB9a63Ae2798171b05ABE37931d79` (Polygon Amoy, chainId 80002).

## Hình ảnh "sổ cấp bằng"
| Thế giới thật | Blockchain |
|---|---|
| Sổ đăng ký cấp bằng của trường | **Contract** — deploy **1 lần** |
| Quy định đầu sổ | code: `onlyOwner`, `_update` |
| Phòng đào tạo cầm bút | **ví relayer** "Unideas ThanhT" (owner) |
| 1 dòng: "bằng số 0 – Lan – hồ sơ tại…" | **1 NFT** = `tokenId → ví`, `tokenURI → link` (mint **mỗi chứng chỉ**) |
| Tủ hồ sơ | file metadata JSON trên S3 (4C) |

## Thư mục `contracts/` = project Node/Hardhat riêng
`contracts/UnideasCertificate.sol` · `test/*.test.js` · `scripts/deploy.js` · `hardhat.config.js` · `package.json` (Hardhat 2.29.1, toolbox 5.0.0, OZ 5.1.0, dotenv) · `.env` (không commit).
Java ↔ Hardhat: pom.xml ↔ package.json · `./mvnw test` ↔ `npx hardhat test` · `@PreAuthorize` ↔ `onlyOwner`.

## Contract gồm 3 loại thứ
- **Biến (storage, lưu vĩnh viễn, ai cũng đọc được dù `private`)**: `_nextTokenId`, `_tokenURIs` + thừa kế `_owners`, `_balances`, `_owner`.
- **Hàm tự viết**: `constructor` (1 lần), `mint` (ghi, tốn gas), `tokenURI` (`view`, đọc miễn phí), `_update` (`internal`, OZ tự gọi).
- **Modifier**: `onlyOwner` (gác cửa trước thân hàm, kiểm `msg.sender == owner`).
- **Hàm thừa kế**: `ownerOf`, `balanceOf`, `name`, `symbol`, `owner`, `transferOwnership`, `transferFrom` (luôn bị chặn).

| Hàm | Một câu |
|---|---|
| `constructor(relayer)` | `ERC721("Unideas Certificate","UNIC")` + `Ownable(relayer)` → owner = ví relayer |
| `mint(to, uri) onlyOwner` | **cấp bằng**: `id = _nextTokenId++` → `_safeMint` (ghi chủ, phát event `Transfer(0x0→to,id)`) → lưu uri. `return id` **không về được backend** → 4C đọc event trong receipt |
| `tokenURI(id) view` | trả **link file JSON metadata** (name, description, attributes). Polygonscan / MetaMask / trang verify tự gọi → tải JSON → hiển thị. Học viên không bấm trực tiếp |
| `_update(...)` | **trạm kiểm soát** mọi lần đổi chủ: `require(from == 0 \|\| to == 0)` → cho mint/burn, **chặn chuyển nhượng** (soulbound). Chặn 1 chỗ = chặn mọi đường |

Ví dụ storage: mint Lan → `_nextTokenId 0→1`, `_owners[0]=Lan`, `_balances[Lan]=1`, `_tokenURIs[0]=link`.
Minh tự gọi mint → revert `OwnableUnauthorizedAccount` (vẫn mất gas). Lan chuyển cho Minh → revert "Soulbound: non-transferable".

## 4 test (mạng giả lập RAM, deploy mới mỗi test)
1. người lạ mint → `OwnableUnauthorizedAccount` · 2. id 0 rồi 1, event, `ownerOf`/`tokenURI` đúng · 3. `transferFrom` + `safeTransferFrom` đều revert · 4. `tokenURI(999)` → `ERC721NonexistentToken`.
Coverage 100% line, 83% branch (nhánh burn không có hàm để test — đúng).
`connect(X)` = ký bằng ví X · `0n` = BigInt · `["safeTransferFrom(address,address,uint256)"]` vì 2 hàm trùng tên.

## Config + deploy
- Không `--network` → mạng giả lập (không cần key). `--network amoy` → RPC thật + key từ `.env`. Thiếu key → deploy lỗi rõ ràng.
- `chainId 80002` trong chữ ký → không phát lại sang mạng khác. Optimizer runs 200.
- Deploy = giao dịch không người nhận, data = bytecode + tham số constructor → ký → RPC → block → `contractAddress` (tính từ address deployer + nonce).
- Ví relayer 1 → ~0.91 POL. Contract: owner = relayer, chưa có NFT.
- CI job `contracts`: `npm ci` → compile → test. **Không deploy** (không có key).

## Bài nói khi bảo vệ
"Contract ERC-721 kế thừa OpenZeppelin, như **sổ cấp bằng công khai**, deploy 1 lần lên Polygon Amoy; mỗi chứng chỉ là 1 NFT. Chỉ ví relayer mint (`onlyOwner`). Soulbound chặn ở `_update`. Trên chuỗi chỉ lưu chủ + link metadata. Ví relayer trả gas, học viên không cần crypto. Ai cũng tự kiểm trên Polygonscan — khác PDF của Udemy."

## Câu hỏi khó
- Sao không lưu DB? → DB phải tin Unideas; blockchain ai cũng tự kiểm, không ai sửa được.
- Lộ key relayer? → mint bằng giả; xử lý `transferOwnership(ví mới)`; production dùng Secrets Manager / multisig.
- Sao Polygon Amoy? → EVM, phí thấp, testnet miễn phí; lên mainnet chỉ đổi RPC/chainId + deploy lại.

## Điểm yếu
- Không có hàm thu hồi (burn/revoke) → cấp nhầm/gian lận không gỡ được. Sửa: `revoke(id) onlyOwner { _burn(id); }` (_update đã cho to==0).
- ⚠️ Không sửa được `tokenURI` sau mint → 4C dùng link presign S3 hết hạn 7 ngày → link trên chuỗi chết vĩnh viễn.
- Metadata (4C) không có trường `image` → MetaMask hiện NFT không hình.
- 1 khoá cho mọi quyền (deploy/owner/mint).
- `_safeMint` trước khi gán uri (callback thấy uri rỗng; vô hại vì onlyOwner).
- Chưa verify source trên Polygonscan (`npx hardhat verify`).

## ⚠️ Sự cố bảo mật trong lúc làm
Đã lỡ dán private key **ví cũ của project chính** vào chat → coi như lộ: không dùng lại; project chính nên `transferOwnership` sang ví mới hoặc deploy contract mới + cập nhật `.env.local`.
