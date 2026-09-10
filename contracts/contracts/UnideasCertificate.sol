// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

import "@openzeppelin/contracts/token/ERC721/ERC721.sol";
import "@openzeppelin/contracts/access/Ownable.sol";

// Chung chi hoan thanh khoa hoc - ERC-721 soulbound (khong the chuyen nhuong). Owner cua contract
// la vi relayer cua backend (private key trong Secrets Manager/bien moi truong) - chi backend
// mint duoc; khong ai transfer duoc, ke ca chu so huu token.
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

    // Soulbound: chan moi transfer, chi cho phep mint (from == 0) va burn (to == 0)
    function _update(address to, uint256 tokenId, address auth) internal override returns (address) {
        address from = _ownerOf(tokenId);
        require(from == address(0) || to == address(0), "Soulbound: non-transferable");
        return super._update(to, tokenId, auth);
    }
}
