import { Badge } from "@/components/ui/badge";
import type { CourseStatus, OrderStatus, UploadStatus } from "@/lib/types";

const courseStatusMap: Record<CourseStatus, { label: string; variant: "secondary" | "success" | "outline" }> = {
  DRAFT: { label: "Bản nháp", variant: "secondary" },
  PUBLISHED: { label: "Đã xuất bản", variant: "success" },
  ARCHIVED: { label: "Đã lưu trữ", variant: "outline" },
};

const orderStatusMap: Record<OrderStatus, { label: string; variant: "secondary" | "success" | "destructive" | "outline" }> = {
  PENDING: { label: "Đang xử lý", variant: "secondary" },
  PAID: { label: "Đã thanh toán", variant: "success" },
  FAILED: { label: "Thất bại", variant: "destructive" },
  CANCELLED: { label: "Đã huỷ", variant: "outline" },
  REFUNDED: { label: "Đã hoàn tiền", variant: "outline" },
};

const uploadStatusMap: Record<UploadStatus, { label: string; variant: "secondary" | "success" | "destructive" }> = {
  PENDING: { label: "Đang xử lý", variant: "secondary" },
  READY: { label: "Sẵn sàng", variant: "success" },
  FAILED: { label: "Lỗi", variant: "destructive" },
};

export function CourseStatusBadge({ status }: { status: CourseStatus }) {
  const s = courseStatusMap[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const s = orderStatusMap[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}

export function UploadStatusBadge({ status }: { status: UploadStatus }) {
  const s = uploadStatusMap[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}
