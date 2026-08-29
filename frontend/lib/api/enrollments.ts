import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, EnrollmentResponse } from "@/lib/types";

export const enrollmentsApi = {
  enrollFree: (courseUuid: string) =>
    unwrap(axiosClient.post<ApiResponse<EnrollmentResponse>>(`/courses/${courseUuid}/enroll`)),

  mine: () => unwrap(axiosClient.get<ApiResponse<EnrollmentResponse[]>>("/enrollments/mine")),
};
