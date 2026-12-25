import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, CourseVideoResponse, EnrollmentResponse, VideoPresignResponse } from "@/lib/types";

export const videosApi = {
  presign: (courseUuid: string, title: string) =>
    unwrap(
      axiosClient.post<ApiResponse<VideoPresignResponse>>(`/courses/${courseUuid}/videos/presign`, {
        title,
      })
    ),

  complete: (courseUuid: string, videoId: number, durationSeconds: number) =>
    unwrap(
      axiosClient.patch<ApiResponse<CourseVideoResponse>>(
        `/courses/${courseUuid}/videos/${videoId}/complete`,
        { durationSeconds }
      )
    ),

  list: (courseUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<CourseVideoResponse[]>>(`/courses/${courseUuid}/videos`)),

  update: (courseUuid: string, videoId: number, title: string) =>
    unwrap(
      axiosClient.patch<ApiResponse<CourseVideoResponse>>(`/courses/${courseUuid}/videos/${videoId}`, { title })
    ),

  remove: (courseUuid: string, videoId: number) =>
    unwrap(axiosClient.delete<ApiResponse<void>>(`/courses/${courseUuid}/videos/${videoId}`)),

  recordProgress: (courseUuid: string, videoId: number, watchedSeconds: number) =>
    unwrap(
      axiosClient.post<ApiResponse<EnrollmentResponse>>(
        `/courses/${courseUuid}/videos/${videoId}/progress`,
        { watchedSeconds }
      )
    ),

  // Upload the file directly to S3 via a presigned URL - doesn't go through the backend, no Authorization header needed.
  uploadToPresignedUrl: async (presignedUrl: string, file: File) => {
    const res = await fetch(presignedUrl, { method: "PUT", body: file });
    if (!res.ok) {
      throw new Error(`Upload S3 thất bại (HTTP ${res.status})`);
    }
  },
};
