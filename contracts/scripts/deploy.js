const { ethers } = require("hardhat");

// Deploy using the relayer wallet (RELAYER_PRIVATE_KEY in hardhat.config.js) as both the
// deployer and the contract owner - a single wallet for simplicity, matching how the backend
// calls mint() later.
async function main() {
  const [relayer] = await ethers.getSigners();
  console.log("Deploying UnideasCertificate with relayer/owner:", relayer.address);

  const Certificate = await ethers.getContractFactory("UnideasCertificate");
  const certificate = await Certificate.deploy(relayer.address);
  await certificate.waitForDeployment();

  const address = await certificate.getAddress();
  console.log("UnideasCertificate deployed at:", address);
  console.log("Save this address as CERTIFICATE_CONTRACT_ADDRESS for the backend.");
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
