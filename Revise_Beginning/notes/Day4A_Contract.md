# Day 4A — Smart contract chứng chỉ NFT (ERC-721 soulbound)

> Commit gốc: `82abce2` (Add UnideasCertificate smart contract: ERC-721 soulbound, Hardhat + tests).
> Package: `Revise_Beginning/contracts/` (project Node/Hardhat riêng, tách biệt hoàn toàn khỏi
> Maven backend). Dùng ví + contract **mới hoàn toàn** cho bản ôn tập này, không tái sử dụng ví/
> private key/contract address của project chính.

## 1. Mục tiêu

Bắt đầu phần Web3 (Tuần 2 lộ trình) bằng mảnh rủi ro kỹ thuật cao nhất trước: viết smart contract
chứng chỉ hoàn thành khoá học dưới dạng NFT **soulbound** (không thể chuyển nhượng) — mỗi học viên
hoàn thành khoá học sẽ được backend (ví relayer) mint 1 NFT đại diện cho chứng chỉ, gắn chết với
địa chỉ ví của học viên, không bán/tặng/chuyển đi được.

## 2. Cấu trúc thư mục `contracts/`

```
contracts/
├── contracts/
│   └── UnideasCertificate.sol   # Smart contract chính
├── scripts/
│   └── deploy.js                # Script deploy lên mạng Amoy (hoặc mạng khác)
├── test/
│   └── UnideasCertificate.test.js  # 4 test Chai/Mocha
├── hardhat.config.js             # Cau hinh Hardhat: Solidity version, network amoy
├── package.json
├── .env                          # KHONG commit (trong .gitignore) - RELAYER_PRIVATE_KEY, AMOY_RPC_URL
└── .gitignore                    # node_modules/, .env, coverage/, artifacts/, cache/, typechain-types/
```

**Lựa chọn công nghệ (giữ nguyên bản gốc):** Hardhat 2 (`2.29.1`) + `@nomicfoundation/hardhat-toolbox`
(`5.0.0`), **không dùng Hardhat 3** (mới ra, API/plugin khác hẳn, test Chai matcher quen thuộc không
tương thích thẳng). OpenZeppelin Contracts `5.1.0` (ERC721 + Ownable). Solidity `0.8.28`.

## 3. Giải thích contract `UnideasCertificate.sol`

```solidity
contract UnideasCertificate is ERC721, Ownable {
    uint256 private _nextTokenId;
    mapping(uint256 => string) private _tokenURIs;

    constructor(address relayer) ERC721("Unideas Certificate", "UNIC") Ownable(relayer) {}

    function mint(address to, string memory uri) external onlyOwner returns (uint256) {
        uint256 tokenId = _nextTokenId++;
        _safeMint(to, tokenId);
        _tokenURIs[tokenId] = uri;
        return tokenId;
    }

    function tokenURI(uint256 tokenId) public view override returns (string memory) {
        _requireOwned(tokenId);
        return _tokenURIs[tokenId];
    }

    function _update(address to, uint256 tokenId, address auth) internal override returns (address) {
        address from = _ownerOf(tokenId);
        require(from == address(0) || to == address(0), "Soulbound: non-transferable");
        return super._update(to, tokenId, auth);
    }
}
```

- **`constructor(address relayer) ... Ownable(relayer)`**: địa chỉ truyền vào lúc deploy trở thành
  `owner` ngay lập tức (OpenZeppelin v5 bắt buộc truyền owner ban đầu vào constructor của `Ownable`).
- **`mint() ... onlyOwner`**: chỉ `owner` (ví relayer của backend) gọi được; ai khác gọi → revert
  `OwnableUnauthorizedAccount`. Đây là lớp bảo vệ đầu tiên: học viên không tự mint chứng chỉ cho
  chính mình được, chỉ backend (sau khi xác nhận hoàn thành khoá học) mới mint hộ.
- **`_nextTokenId++`**: tokenId tăng dần tuần tự từ 0, không trùng, dễ dự đoán thứ tự cấp chứng chỉ.
- **`tokenURI()` override + `_requireOwned(tokenId)`**: trả về link metadata (thường JSON trên IPFS)
  của token. `_requireOwned` tự revert `ERC721NonexistentToken` nếu tokenId chưa từng mint.
- **`_update()` override — cơ chế soulbound**: hook nội bộ của OpenZeppelin v5, được gọi mỗi khi
  quyền sở hữu 1 token thay đổi (mint, transfer, burn đều đi qua đây).
  - `from = _ownerOf(tokenId)`: chủ sở hữu hiện tại (địa chỉ `0x0` nếu đang mint, token chưa tồn tại).
  - `require(from == address(0) || to == address(0), ...)`: chỉ cho qua nếu là **mint**
    (`from == 0`) hoặc **burn** (`to == 0`, chuyển về không ai sở hữu). Transfer giữa 2 địa chỉ
    thật (`from != 0 && to != 0`) đều bị chặn — đây là bản chất "soulbound".
  - Contract không có hàm `burn()` công khai nào → trên thực tế không ai burn được, chứng chỉ vĩnh
    viễn gắn chết với người nhận.

## 4. 4 test (`test/UnideasCertificate.test.js`)

| # | Test | Khẳng định |
|---|------|------------|
| 1 | Access control | `other` (không phải owner) gọi `mint()` → revert `OwnableUnauthorizedAccount` |
| 2 | tokenId + tokenURI | Mint 2 lần liên tiếp → tokenId `0`, `1` tăng dần đúng thứ tự; event `Transfer(0x0, to, tokenId)`; `tokenURI()`/`ownerOf()` đúng |
| 3 | Soulbound | Học viên tự `transferFrom`/`safeTransferFrom` token của mình đi → cả 2 đều revert `"Soulbound: non-transferable"` |
| 4 | Token không tồn tại | `tokenURI(999)` (chưa mint) → revert `ERC721NonexistentToken(999)` |

Kết quả chạy local: **4/4 test pass**. Coverage: **100% statement/function/line**, **83.33% branch**
(nhánh `to == address(0)` trong `_update()` không được test tới vì contract không expose `burn()` —
đây là kết quả đúng/dự kiến, không phải thiếu sót).

## 5. Các bước deploy đã thực hiện

1. Tạo ví MetaMask mới "Unideas ThanhT" — dùng làm cả deployer lẫn `owner` của contract.
2. Thêm mạng Polygon Amoy testnet (chainId `80002`) vào MetaMask.
   - RPC endpoint cũ trong tài liệu gốc (`rpc-amoy.polygon.technology`) đã ngừng hoạt động từ
     tháng 7/2026 → dùng `https://polygon-amoy-bor-rpc.publicnode.com` thay thế.
3. Lấy POL testnet từ **faucet chính thức Polygon** (`faucet.polygon.technology`, xác thực qua
   Discord) — các faucet khác (Alchemy, QuickNode, Chainlink) hiện đều yêu cầu ví phải có sẵn ETH/
   LINK thật trên Ethereum Mainnet để chống spam, không phù hợp với ví mới tinh.
4. Đặt biến môi trường trong file `contracts/.env` (không commit, nằm trong `.gitignore`):
   `AMOY_RPC_URL`, `RELAYER_PRIVATE_KEY`. Cài thêm `dotenv` (devDependency), nạp bằng
   `require("dotenv").config()` ở đầu `hardhat.config.js`.
5. Kiểm tra số dư ví relayer trước deploy: **1 POL**.
6. Chạy `npx hardhat run scripts/deploy.js --network amoy` → deploy thành công, tốn ~0.09 POL phí
   gas, còn lại ~0.91 POL.
7. Xác nhận trên Amoy Polygonscan: 1 giao dịch "Contract Creation", đúng địa chỉ.
8. Gọi `name()` / `symbol()` / `owner()` qua script Hardhat tạm — xác nhận `owner()` chính xác là
   địa chỉ ví relayer "Unideas ThanhT".

## 6. Biến môi trường cần có (chỉ liệt kê TÊN, không có giá trị)

| Biến | Dùng ở đâu | Ghi chú |
|------|-----------|---------|
| `AMOY_RPC_URL` | `contracts/hardhat.config.js` | RPC endpoint Amoy, không bí mật nhưng vẫn qua env để dễ đổi |
| `RELAYER_PRIVATE_KEY` | `contracts/hardhat.config.js` | Private key ví relayer — **tuyệt đối không commit**, chỉ trong `.env` (đã gitignore) |
| `WEB3_CONTRACT_ADDRESS` | Backend (dùng ở Day 4C) | Địa chỉ contract đã deploy — thông tin công khai, an toàn để ghi lại |

## 7. Địa chỉ contract testnet (công khai, an toàn để ghi)

```
Mạng: Polygon Amoy Testnet (chainId 80002)
Contract: UnideasCertificate
Địa chỉ:  0x7E1918247bCDB9a63Ae2798171b05ABE37931d79
Explorer: https://amoy.polygonscan.com/address/0x7E1918247bCDB9a63Ae2798171b05ABE37931d79
```

## 8. CI

Thêm job `contracts` (compile + test) vào `Revise_Beginning/.github/workflows/ci.yml`, cùng mẫu với
job `backend` đã có — dùng `actions/checkout@v4` + `actions/setup-node@v4` để nhất quán với phiên
bản action đang dùng trong file này (bản gốc ở project chính đã bump lên `v5`/`v6` ở một commit sau
đó, nhưng commit đó không được chép vào Revise_Beginning nên giữ nguyên `v4` cho đồng bộ).

## 9. Hỏi đáp khi bảo vệ đồ án

**Q: Vì sao không dùng Hardhat 3?**
A: Hardhat 3 mới phát hành, thay đổi cách viết plugin và API test khá nhiều so với Hardhat 2 +
hardhat-toolbox — chọn bản ổn định, tài liệu/Chai matcher quen thuộc hơn, giảm rủi ro cho phần đã
được đánh giá là rủi ro kỹ thuật cao nhất của lộ trình.

**Q: Vì sao soulbound lại chặn ở `_update()` thay vì override `transferFrom()`/`safeTransferFrom()`
trực tiếp?**
A: Trong OpenZeppelin v5, mọi hàm transfer/mint/burn public đều đi qua `_update()` ở tầng thấp nhất
— chặn đúng 1 chỗ duy nhất đảm bảo không sót đường nào (kể cả các hàm nội bộ gọi chéo nhau), thay
vì phải nhớ override từng hàm public riêng lẻ.

**Q: Ai giữ private key ví relayer, rủi ro gì nếu lộ?**
A: Production sẽ lưu trong AWS Secrets Manager (như các secret khác của backend, xem CLAUDE.md mục
4), không bao giờ hardcode hay commit. Nếu lộ, kẻ tấn công có thể mint chứng chỉ giả — vì vậy
`onlyOwner` + quản lý key chặt chẽ là lớp phòng thủ quan trọng nhất.

**Q: Vì sao tokenURI lưu trong mapping riêng thay vì theo chuẩn `baseURI + tokenId`?**
A: Mỗi chứng chỉ có nội dung/metadata khác nhau hoàn toàn (tên khoá học, tên học viên, ngày hoàn
thành...) nên cần URI tuỳ ý cho từng token, không theo được pattern nối chuỗi `baseURI/tokenId.json`
cố định.
