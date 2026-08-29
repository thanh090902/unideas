import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, PageResponse, UserResponse, UserRole } from "@/lib/types";

export type UserCreatePayload = {
  email: string;
  username: string;
  password: string;
  fullName: string;
  role: Extract<UserRole, "INSTRUCTOR" | "ADMIN">;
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
};
