import { axiosClient, unwrap } from "@/lib/axiosClient";
import type {
  ApiResponse,
  ExamAnswerResultResponse,
  ExamAttemptSummaryResponse,
  ExamDetailResponse,
  ExamListItemResponse,
  ExamResponse,
  ExamStartResponse,
  ExamSubmitResultResponse,
  ExamType,
} from "@/lib/types";

export type ExamQuestionPayload = {
  questionText: string;
  options: string[];
  correctOptionIndex: number;
};

export type ExamCreatePayload = {
  type: ExamType;
  title: string;
  timeLimitMinutes: number;
  passingScorePercent: number;
  maxAttempts: number;
  questionsPerAttempt: number;
  questions: ExamQuestionPayload[];
};

export const examApi = {
  list: (courseUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<ExamListItemResponse[]>>(`/courses/${courseUuid}/exams`)),

  createOrUpdate: (courseUuid: string, payload: ExamCreatePayload) =>
    unwrap(axiosClient.post<ApiResponse<ExamResponse>>(`/courses/${courseUuid}/exams`, payload)),

  getForEdit: (examUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<ExamDetailResponse>>(`/exams/${examUuid}`)),

  start: (examUuid: string) =>
    unwrap(axiosClient.post<ApiResponse<ExamStartResponse>>(`/exams/${examUuid}/start`)),

  answer: (attemptUuid: string, selectedOptionIndex: number) =>
    unwrap(
      axiosClient.post<ApiResponse<ExamAnswerResultResponse>>(`/exams/attempts/${attemptUuid}/answer`, {
        selectedOptionIndex,
      })
    ),

  submit: (attemptUuid: string) =>
    unwrap(axiosClient.post<ApiResponse<ExamSubmitResultResponse>>(`/exams/attempts/${attemptUuid}/submit`)),

  proctorEvent: (attemptUuid: string, eventType: string) =>
    axiosClient.post(`/exams/attempts/${attemptUuid}/proctor-event`, { eventType }).catch(() => {
      // fire-and-forget - khong lam gian doan bai lam neu request nay that bai
    }),

  instructorAttempts: (examUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<ExamAttemptSummaryResponse[]>>(`/exams/${examUuid}/attempts`)),
};
