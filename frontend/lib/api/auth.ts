import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, AuthResponse, UserResponse } from "@/lib/types";

export type RegisterPayload = {
  email: string;
  username: string;
  password: string;
  fullName: string;
};

export type LoginPayload = {
  username: string;
  password: string;
};

export const authApi = {
  register: (payload: RegisterPayload) =>
    unwrap(axiosClient.post<ApiResponse<UserResponse>>("/auth/register", payload)),

  login: (payload: LoginPayload) =>
    unwrap(axiosClient.post<ApiResponse<AuthResponse>>("/auth/login", payload)),

  logout: (refreshToken: string) =>
    unwrap(axiosClient.post<ApiResponse<void>>("/auth/logout", { refreshToken })),

  me: () => unwrap(axiosClient.get<ApiResponse<UserResponse>>("/auth/me")),

  verifyEmail: (token: string) =>
    unwrap(axiosClient.post<ApiResponse<void>>("/auth/verify-email", { token })),

  exchangeOAuthCode: (code: string) =>
    unwrap(axiosClient.post<ApiResponse<AuthResponse>>("/auth/oauth2/exchange", { code })),
};
