import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, PageResponse, RatingResponse, RatingSummaryResponse } from "@/lib/types";

export const ratingsApi = {
  summary: (courseUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<RatingSummaryResponse>>(`/courses/${courseUuid}/ratings/summary`)),

  list: (courseUuid: string, page = 0, size = 10) =>
    unwrap(
      axiosClient.get<ApiResponse<PageResponse<RatingResponse>>>(`/courses/${courseUuid}/ratings`, {
        params: { page, size },
      })
    ),

  mine: (courseUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<RatingResponse | null>>(`/courses/${courseUuid}/ratings/mine`)),

  upsert: (courseUuid: string, payload: { rating: number; comment?: string }) =>
    unwrap(axiosClient.post<ApiResponse<RatingResponse>>(`/courses/${courseUuid}/ratings`, payload)),
};
