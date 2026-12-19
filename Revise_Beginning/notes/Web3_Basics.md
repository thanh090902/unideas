# Web3 từ con số 0 — nền tảng để hiểu Day 4 (NFT chứng chỉ)

## 1. Blockchain = một sổ cái công khai, không ai sửa được
- Hàng nghìn máy (node) trên thế giới cùng giữ **một bản sao giống hệt** của một cuốn sổ.
- Muốn ghi thêm dòng mới → gửi **giao dịch (transaction)** → các node kiểm tra → gom vào **block** → nối vào chuỗi.
- Đã ghi thì **không sửa/xoá được** (sửa 1 máy, nghìn máy kia không đồng ý). Ai cũng **đọc được**.
- So với DB của Unideas: DB do mình quản, mình sửa được, người ngoài phải tin mình. Blockchain: không ai (kể cả mình) sửa được, ai cũng tự kiểm.

## 2. Ví (wallet) = cặp khoá
| Thứ | Giống như | Công khai? |
|---|---|---|
| **Private key** (64 ký tự hex) | chữ ký + chìa khoá két | **TUYỆT ĐỐI bí mật** — ai có là toàn quyền ví |
| **Address** (`0x` + 40 ký tự) | số tài khoản ngân hàng | công khai, đưa ai cũng được |
| **Seed phrase** (12 từ) | chìa khoá gốc sinh ra **mọi** account trong MetaMask | bí mật hơn cả private key |
- Address được **tính ra từ** private key (một chiều: có key → ra address; có address → không ra key).
- **Không có "quên mật khẩu"**: mất key = mất ví; lộ key = người khác dùng ví.
- **MetaMask** = app giữ private key và ký giao dịch giùm, không phải ngân hàng. "Account" trong MetaMask = 1 cặp khoá.

## 3. Mạng: mainnet vs testnet
| | Mainnet | Testnet (Amoy) |
|---|---|---|
| Tiền | thật | giả, miễn phí |
| Polygon | Polygon PoS (chainId 137) | **Polygon Amoy (chainId 80002)** |
- **chainId** = số định danh mạng, nằm trong chữ ký → giao dịch ký cho Amoy không dùng lại được ở mạng khác.
- Cùng 1 address dùng được trên mọi mạng EVM, nhưng **số dư mỗi mạng riêng**.

## 4. RPC = cổng để nói chuyện với blockchain
- App (MetaMask, Hardhat, backend web3j) không tự là node → gửi yêu cầu tới **một node** qua URL RPC (JSON-RPC).
- Hai loại yêu cầu: **đọc** (`eth_call`, `eth_getBalance` — miễn phí, không ký) và **ghi** (`eth_sendRawTransaction` — phải ký, tốn gas).
- RPC chết → đổi URL khác (đã gặp: `rpc-amoy.polygon.technology` ngừng → dùng `polygon-amoy-bor-rpc.publicnode.com`). RPC **không giữ tiền/dữ liệu của mình**, chỉ là cổng.

## 5. Gas và POL
- Mỗi **giao dịch ghi** bắt hàng nghìn node làm việc → phải trả phí = **gas**, trả bằng đồng gốc của mạng: **POL** (Polygon).
- Phí = lượng gas dùng × giá gas. Deploy (lưu cả contract) đắt (~0.09 POL); mint rẻ hơn nhiều; **đọc miễn phí**.
- Giao dịch **revert** (bị từ chối) → mọi thay đổi huỷ, **nhưng phí đã dùng vẫn mất**.
- **Faucet** = "vòi nước" phát POL testnet miễn phí, có chống spam (Polygon faucet: xác thực Discord; Alchemy/QuickNode/Chainlink đòi ví có tiền thật mainnet).

## 6. Smart contract = chương trình sống trên blockchain
- Viết bằng **Solidity** → compile ra **bytecode** + **ABI** (bản mô tả hàm, để app biết gọi thế nào).
- **Deploy** = gửi 1 giao dịch đặc biệt (không có người nhận, data = bytecode) → contract có **địa chỉ riêng** (tính từ address người deploy + nonce).
- Sau deploy: code **không sửa được**; dữ liệu (storage) chỉ đổi qua các hàm contract cho phép.
- `msg.sender` = ai ký giao dịch → contract dùng để phân quyền (`onlyOwner`).

## 7. NFT (ERC-721)
- **Token** = dòng ghi trong storage của contract: `tokenId → chủ sở hữu`.
- ERC-20 (tiền): mọi đơn vị như nhau. **ERC-721 (NFT)**: mỗi token có id riêng, không thay thế nhau.
- NFT **không chứa ảnh/tài liệu** — chỉ chứa **link (tokenURI)** tới file metadata JSON nằm ở ngoài.
- **Soulbound** = NFT không chuyển nhượng được (chứng chỉ gắn chặt người nhận).

## 8. Explorer (Polygonscan)
- "Google" của blockchain: xem mọi giao dịch, ví, contract, NFT. Amoy: `amoy.polygonscan.com`.
- Đây là cách **người ngoài kiểm chứng** chứng chỉ mà không cần tin Unideas.

## 9. Ghép vào những gì đã làm ở Day 4A
| Việc đã làm | Khái niệm |
|---|---|
| Tạo ví "Unideas ThanhT" | sinh **cặp khoá** mới (mục 2) |
| Thêm mạng Amoy, chainId 80002 | chọn **testnet** (mục 3) |
| Lỗi RPC → đổi publicnode | đổi **cổng** vào mạng (mục 4) |
| Faucet → 1 POL | xin **tiền gas** testnet (mục 5) |
| Export private key → `contracts/.env` | Hardhat cần key để **ký** giao dịch deploy (mục 2, 6) |
| `npx hardhat run scripts/deploy.js --network amoy` | gửi **giao dịch deploy** → contract `0x7E19…1d79` (mục 6) |
| Polygonscan | **explorer** kiểm chứng (mục 8) |
| Ví "Unideas Student" (4B) | ví **nhận** NFT, không cần POL |

## 10. Quy tắc an toàn
- Không bao giờ dán private key / seed phrase vào bất kỳ chat nào (kể cả AI), email, screenshot, git.
- Key đã lỡ lộ → coi như **mất**, không dùng lại cho việc gì quan trọng.
- Ví relayer chỉ giữ ít POL đủ trả gas.
