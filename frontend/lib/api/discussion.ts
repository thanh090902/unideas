import { axiosClient, unwrap } from "@/lib/axiosClient";
import type {
  ApiResponse,
  AttachmentPresignResponse,
  CommentResponse,
  ModerationDecision,
  PostResponse,
  ReactionSummaryResponse,
  ReactionType,
} from "@/lib/types";

export const coursePostApi = {
  list: (courseUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<PostResponse[]>>(`/courses/${courseUuid}/posts`)),

  create: (courseUuid: string, content: string, imageKey?: string | null) =>
    unwrap(
      axiosClient.post<ApiResponse<PostResponse>>(`/courses/${courseUuid}/posts`, {
        content,
        imageKey: imageKey ?? null,
      })
    ),

  moderate: (postUuid: string, decision: ModerationDecision) =>
    unwrap(axiosClient.patch<ApiResponse<PostResponse>>(`/posts/${postUuid}/moderate`, { decision })),

  // Dung chung cho ca post lan comment - xem postCommentApi.create ben duoi.
  presignAttachment: (contentType: string) =>
    unwrap(
      axiosClient.post<ApiResponse<AttachmentPresignResponse>>("/posts/attachments/presign", { contentType })
    ),
};

export const postCommentApi = {
  list: (postUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<CommentResponse[]>>(`/posts/${postUuid}/comments`)),

  create: (postUuid: string, content: string, parentCommentUuid?: string, imageKey?: string | null) =>
    unwrap(
      axiosClient.post<ApiResponse<CommentResponse>>(`/posts/${postUuid}/comments`, {
        content,
        parentCommentUuid: parentCommentUuid ?? null,
        imageKey: imageKey ?? null,
      })
    ),
};

export const reactionApi = {
  reactToPost: (postUuid: string, type: ReactionType) =>
    unwrap(axiosClient.put<ApiResponse<ReactionSummaryResponse>>(`/posts/${postUuid}/reactions`, { type })),

  unreactToPost: (postUuid: string) =>
    unwrap(axiosClient.delete<ApiResponse<void>>(`/posts/${postUuid}/reactions`)),

  reactToComment: (commentUuid: string, type: ReactionType) =>
    unwrap(axiosClient.put<ApiResponse<ReactionSummaryResponse>>(`/comments/${commentUuid}/reactions`, { type })),

  unreactToComment: (commentUuid: string) =>
    unwrap(axiosClient.delete<ApiResponse<void>>(`/comments/${commentUuid}/reactions`)),
};
