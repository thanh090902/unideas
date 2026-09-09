import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, QuizAttemptResultResponse, QuizResponse } from "@/lib/types";

export type QuizQuestionPayload = {
  questionText: string;
  options: string[];
  correctOptionIndex: number;
};

export type QuizCreatePayload = {
  title: string;
  questions: QuizQuestionPayload[];
};

export type QuizSubmitPayload = {
  answers: { questionId: number; selectedOptionIndex: number }[];
};

export const quizApi = {
  get: (courseUuid: string, videoId: number) =>
    unwrap(axiosClient.get<ApiResponse<QuizResponse>>(`/courses/${courseUuid}/videos/${videoId}/quiz`)),

  createOrUpdate: (courseUuid: string, videoId: number, payload: QuizCreatePayload) =>
    unwrap(
      axiosClient.post<ApiResponse<QuizResponse>>(`/courses/${courseUuid}/videos/${videoId}/quiz`, payload)
    ),

  submit: (quizId: number, payload: QuizSubmitPayload) =>
    unwrap(axiosClient.post<ApiResponse<QuizAttemptResultResponse>>(`/quiz/${quizId}/attempts`, payload)),
};
