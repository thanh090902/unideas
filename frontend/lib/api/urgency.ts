import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, UrgencyQueueItemResponse } from "@/lib/types";

export const urgencyApi = {
  queue: (onlyPending: boolean) =>
    unwrap(axiosClient.get<ApiResponse<UrgencyQueueItemResponse[]>>(`/urgency`, { params: { onlyPending } })),

  acknowledge: (escalationUuid: string) =>
    unwrap(axiosClient.patch<ApiResponse<UrgencyQueueItemResponse>>(`/urgency/${escalationUuid}/acknowledge`)),
};
