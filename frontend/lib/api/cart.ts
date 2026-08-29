import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, CartResponse } from "@/lib/types";

export const cartApi = {
  get: () => unwrap(axiosClient.get<ApiResponse<CartResponse>>("/cart")),

  addItem: (courseId: string) =>
    unwrap(axiosClient.post<ApiResponse<CartResponse>>("/cart/items", { courseId })),

  removeItem: (courseId: string) =>
    unwrap(axiosClient.delete<ApiResponse<CartResponse>>(`/cart/items/${courseId}`)),
};
