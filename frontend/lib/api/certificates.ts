import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, CertificateSummaryResponse, CertificateVerifyItemResponse } from "@/lib/types";

export const certificatesApi = {
  mine: () => unwrap(axiosClient.get<ApiResponse<CertificateSummaryResponse[]>>("/certificates/mine")),

  verify: (wallet: string) =>
    unwrap(
      axiosClient.get<ApiResponse<CertificateVerifyItemResponse[]>>("/certificates/verify", {
        params: { wallet },
      })
    ),
};
