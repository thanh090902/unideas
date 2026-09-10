const { ethers } = require("hardhat");

// Deploy voi vi relayer (RELAYER_PRIVATE_KEY trong hardhat.config.js) lam ca nguoi deploy lan
// owner cua contract - dung 1 vi duy nhat cho don gian, khop voi cach backend goi mint() sau nay.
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
