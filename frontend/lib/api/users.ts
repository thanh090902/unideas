import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, PageResponse, UserResponse, UserRole } from "@/lib/types";

export type UserCreatePayload = {
  email: string;
  username: string;
  password: string;
  fullName: string;
  role: Extract<UserRole, "INSTRUCTOR" | "ADMIN">;
};

export type UserUpdatePayload = {
  email: string;
  fullName: string;
  role: Extract<UserRole, "INSTRUCTOR" | "ADMIN">;
};

export type ProfileUpdatePayload = {
  fullName: string;
  email: string;
};

export const usersApi = {
  list: (role?: UserRole, page = 0, size = 10) =>
    unwrap(
      axiosClient.get<ApiResponse<PageResponse<UserResponse>>>("/users", {
        params: { role, page, size },
      })
    ),

  create: (payload: UserCreatePayload) =>
    unwrap(axiosClient.post<ApiResponse<UserResponse>>("/users", payload)),

  instructors: () => unwrap(axiosClient.get<ApiResponse<UserResponse[]>>("/users/instructors")),

  update: (uuid: string, payload: UserUpdatePayload) =>
    unwrap(axiosClient.patch<ApiResponse<UserResponse>>(`/users/${uuid}`, payload)),

  suspend: (uuid: string) => unwrap(axiosClient.patch<ApiResponse<UserResponse>>(`/users/${uuid}/suspend`)),

  unsuspend: (uuid: string) => unwrap(axiosClient.patch<ApiResponse<UserResponse>>(`/users/${uuid}/unsuspend`)),

  updateMe: (payload: ProfileUpdatePayload) =>
    unwrap(axiosClient.patch<ApiResponse<UserResponse>>("/users/me", payload)),
};
