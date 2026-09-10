require("@nomicfoundation/hardhat-toolbox");

// Khong bao gio commit private key/API key that vao day - doc qua bien moi truong, giong quy uoc
// secret cua backend (xem CLAUDE.md muc 4). Chua co gia tri that thi deploy len Amoy se that bai
// co kiem soat (bao ro thieu bien), khong anh huong gi den test local (mang "hardhat" mac dinh).
const AMOY_RPC_URL = process.env.AMOY_RPC_URL || "";
const RELAYER_PRIVATE_KEY = process.env.RELAYER_PRIVATE_KEY || "";

/** @type import('hardhat/config').HardhatUserConfig */
module.exports = {
  solidity: {
    version: "0.8.28",
    settings: {
      optimizer: { enabled: true, runs: 200 },
    },
  },
  networks: {
    amoy: {
      url: AMOY_RPC_URL || "https://rpc-amoy.polygon.technology",
      accounts: RELAYER_PRIVATE_KEY ? [RELAYER_PRIVATE_KEY] : [],
      chainId: 80002,
    },
  },
};
