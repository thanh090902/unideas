import { axiosClient, unwrap } from "@/lib/axiosClient";
import type {
  ApiResponse,
  CommentResponse,
  ModerationDecision,
  PostResponse,
  ReactionSummaryResponse,
  ReactionType,
} from "@/lib/types";

export const coursePostApi = {
  list: (courseUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<PostResponse[]>>(`/courses/${courseUuid}/posts`)),

  create: (courseUuid: string, content: string) =>
    unwrap(axiosClient.post<ApiResponse<PostResponse>>(`/courses/${courseUuid}/posts`, { content })),

  moderate: (postUuid: string, decision: ModerationDecision) =>
    unwrap(axiosClient.patch<ApiResponse<PostResponse>>(`/posts/${postUuid}/moderate`, { decision })),
};

export const postCommentApi = {
  list: (postUuid: string) =>
    unwrap(axiosClient.get<ApiResponse<CommentResponse[]>>(`/posts/${postUuid}/comments`)),

  create: (postUuid: string, content: string, parentCommentUuid?: string) =>
    unwrap(
      axiosClient.post<ApiResponse<CommentResponse>>(`/posts/${postUuid}/comments`, {
        content,
        parentCommentUuid: parentCommentUuid ?? null,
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
