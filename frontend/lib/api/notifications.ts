import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, NotificationResponse, UnreadCountResponse } from "@/lib/types";

export const notificationApi = {
  list: () => unwrap(axiosClient.get<ApiResponse<NotificationResponse[]>>(`/notifications`)),

  unreadCount: () => unwrap(axiosClient.get<ApiResponse<UnreadCountResponse>>(`/notifications/unread-count`)),

  markRead: (uuid: string) => unwrap(axiosClient.patch<ApiResponse<void>>(`/notifications/${uuid}/read`)),

  markAllRead: () => unwrap(axiosClient.patch<ApiResponse<void>>(`/notifications/read-all`)),
};
