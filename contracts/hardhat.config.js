require("@nomicfoundation/hardhat-toolbox");

// Never commit a real private key/API key here - read from environment variables, following the
// same secret convention as the backend (see CLAUDE.md section 4). Without real values, deploying
// to Amoy fails in a controlled way (a clear missing-variable error), with no effect on local
// tests (the default "hardhat" network).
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
      url: AMOY_RPC_URL || "https://polygon-amoy.drpc.org",
      accounts: RELAYER_PRIVATE_KEY ? [RELAYER_PRIVATE_KEY] : [],
      chainId: 80002,
    },
  },
};
