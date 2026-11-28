import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { ApiResponse, CategoryResponse } from "@/lib/types";

export const categoriesApi = {
  list: () => unwrap(axiosClient.get<ApiResponse<CategoryResponse[]>>("/categories")),

  create: (name: string) =>
    unwrap(axiosClient.post<ApiResponse<CategoryResponse>>("/categories", { name })),

  update: (id: number, name: string) =>
    unwrap(axiosClient.patch<ApiResponse<CategoryResponse>>(`/categories/${id}`, { name })),

  remove: (id: number) => unwrap(axiosClient.delete<ApiResponse<void>>(`/categories/${id}`)),
};
