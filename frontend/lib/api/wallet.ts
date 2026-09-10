import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, WalletNonceResponse, WalletStatusResponse } from "@/lib/types";

export const walletApi = {
  status: () => unwrap(axiosClient.get<ApiResponse<WalletStatusResponse>>("/auth/wallet/me")),

  linkNonce: (walletAddress: string) =>
    unwrap(axiosClient.post<ApiResponse<WalletNonceResponse>>("/auth/wallet/link/nonce", { walletAddress })),

  linkVerify: (signature: string) =>
    unwrap(axiosClient.post<ApiResponse<void>>("/auth/wallet/link/verify", { signature })),
};
