import { axiosClient, unwrap } from "@/lib/axiosClient";
import type {
  ApiResponse,
  CourseDetailResponse,
  CourseStatus,
  CourseSummaryResponse,
  PageResponse,
  ThumbnailPresignResponse,
} from "@/lib/types";

export type CourseFormPayload = {
  title: string;
  description?: string;
  categoryId?: number | null;
  price: number;
  currency: string;
  strictProgressEnabled?: boolean;
};

export const coursesApi = {
  search: (params: { keyword?: string; category?: number | null; page?: number; size?: number }) =>
    unwrap(
      axiosClient.get<ApiResponse<PageResponse<CourseSummaryResponse>>>("/courses", {
        params: {
          keyword: params.keyword || undefined,
          category: params.category || undefined,
          page: params.page ?? 0,
          size: params.size ?? 12,
        },
      })
    ),

  detail: (uuid: string) =>
    unwrap(axiosClient.get<ApiResponse<CourseDetailResponse>>(`/courses/${uuid}`)),

  mine: () => unwrap(axiosClient.get<ApiResponse<CourseSummaryResponse[]>>("/courses/mine")),

  create: (payload: CourseFormPayload) =>
    unwrap(axiosClient.post<ApiResponse<CourseSummaryResponse>>("/courses", payload)),

  update: (uuid: string, payload: CourseFormPayload) =>
    unwrap(axiosClient.patch<ApiResponse<CourseSummaryResponse>>(`/courses/${uuid}`, payload)),

  publish: (uuid: string) =>
    unwrap(axiosClient.patch<ApiResponse<CourseSummaryResponse>>(`/courses/${uuid}/publish`)),

  presignThumbnail: (uuid: string) =>
    unwrap(axiosClient.post<ApiResponse<ThumbnailPresignResponse>>(`/courses/${uuid}/thumbnail/presign`)),

  completeThumbnail: (uuid: string) =>
    unwrap(axiosClient.patch<ApiResponse<CourseSummaryResponse>>(`/courses/${uuid}/thumbnail/complete`)),

  cheer: (uuid: string) => unwrap(axiosClient.post<ApiResponse<void>>(`/courses/${uuid}/cheer`)),

  unpublish: (uuid: string) =>
    unwrap(axiosClient.patch<ApiResponse<CourseSummaryResponse>>(`/courses/${uuid}/unpublish`)),

  archive: (uuid: string) =>
    unwrap(axiosClient.patch<ApiResponse<CourseSummaryResponse>>(`/courses/${uuid}/archive`)),

  unarchive: (uuid: string) =>
    unwrap(axiosClient.patch<ApiResponse<CourseSummaryResponse>>(`/courses/${uuid}/unarchive`)),

  // Admin: moi course bat ke status/chu so huu.
  adminSearch: (params: {
    status?: CourseStatus | "";
    keyword?: string;
    category?: number | null;
    instructor?: string | null;
    page?: number;
    size?: number;
  }) =>
    unwrap(
      axiosClient.get<ApiResponse<PageResponse<CourseSummaryResponse>>>("/courses/admin", {
        params: {
          status: params.status || undefined,
          keyword: params.keyword || undefined,
          category: params.category || undefined,
          instructor: params.instructor || undefined,
          page: params.page ?? 0,
          size: params.size ?? 20,
        },
      })
    ),
};
