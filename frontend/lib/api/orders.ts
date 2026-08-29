import { axiosClient, unwrap } from "@/lib/axiosClient";
import type {
  ApiResponse,
  OrderCheckoutResponse,
  OrderDetailResponse,
  OrderStatus,
  OrderSummaryResponse,
  PageResponse,
  PaymentResponse,
} from "@/lib/types";

export const ordersApi = {
  checkout: () => unwrap(axiosClient.post<ApiResponse<OrderCheckoutResponse>>("/orders/checkout")),

  mine: (page = 0, size = 10) =>
    unwrap(
      axiosClient.get<ApiResponse<PageResponse<OrderSummaryResponse>>>("/orders/mine", {
        params: { page, size },
      })
    ),

  detail: (orderId: string) =>
    unwrap(axiosClient.get<ApiResponse<OrderDetailResponse>>(`/orders/${orderId}`)),

  adminList: (status?: OrderStatus, page = 0, size = 10) =>
    unwrap(
      axiosClient.get<ApiResponse<PageResponse<OrderSummaryResponse>>>("/orders", {
        params: { status, page, size },
      })
    ),

  paymentsForOrder: (orderId: string) =>
    unwrap(axiosClient.get<ApiResponse<PaymentResponse[]>>(`/payments/order/${orderId}`)),
};
