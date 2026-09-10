const { expect } = require("chai");
const { ethers } = require("hardhat");

describe("UnideasCertificate", function () {
  let certificate, relayer, student, other;

  beforeEach(async function () {
    [relayer, student, other] = await ethers.getSigners();
    const Certificate = await ethers.getContractFactory("UnideasCertificate");
    certificate = await Certificate.deploy(relayer.address);
    await certificate.waitForDeployment();
  });

  it("reverts mint() when called by anyone other than the owner (relayer)", async function () {
    await expect(
      certificate.connect(other).mint(student.address, "ipfs://metadata/1.json")
    ).to.be.revertedWithCustomError(certificate, "OwnableUnauthorizedAccount");
  });

  it("mints with increasing tokenId and the correct tokenURI", async function () {
    await expect(certificate.connect(relayer).mint(student.address, "ipfs://metadata/0.json"))
      .to.emit(certificate, "Transfer")
      .withArgs(ethers.ZeroAddress, student.address, 0n);

    expect(await certificate.tokenURI(0)).to.equal("ipfs://metadata/0.json");
    expect(await certificate.ownerOf(0)).to.equal(student.address);

    await certificate.connect(relayer).mint(other.address, "ipfs://metadata/1.json");
    expect(await certificate.tokenURI(1)).to.equal("ipfs://metadata/1.json");
    expect(await certificate.ownerOf(1)).to.equal(other.address);
  });

  it("reverts transferFrom and safeTransferFrom for any minted token", async function () {
    await certificate.connect(relayer).mint(student.address, "ipfs://metadata/0.json");

    await expect(
      certificate.connect(student).transferFrom(student.address, other.address, 0)
    ).to.be.revertedWith("Soulbound: non-transferable");

    await expect(
      certificate.connect(student)["safeTransferFrom(address,address,uint256)"](student.address, other.address, 0)
    ).to.be.revertedWith("Soulbound: non-transferable");
  });

  it("reverts tokenURI() for a token that doesn't exist", async function () {
    await expect(certificate.tokenURI(999))
      .to.be.revertedWithCustomError(certificate, "ERC721NonexistentToken")
      .withArgs(999);
  });
});
