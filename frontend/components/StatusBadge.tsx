import { Badge } from "@/components/ui/badge";
import type { CourseStatus, OrderStatus, UploadStatus } from "@/lib/types";

const courseStatusMap: Record<CourseStatus, { label: string; variant: "secondary" | "success" | "outline" }> = {
  DRAFT: { label: "Draft", variant: "secondary" },
  PUBLISHED: { label: "Published", variant: "success" },
  ARCHIVED: { label: "Archived", variant: "outline" },
};

const orderStatusMap: Record<OrderStatus, { label: string; variant: "secondary" | "success" | "destructive" | "outline" }> = {
  PENDING: { label: "Pending", variant: "secondary" },
  PAID: { label: "Paid", variant: "success" },
  FAILED: { label: "Failed", variant: "destructive" },
  CANCELLED: { label: "Cancelled", variant: "outline" },
  REFUNDED: { label: "Refunded", variant: "outline" },
};

const uploadStatusMap: Record<UploadStatus, { label: string; variant: "secondary" | "success" | "destructive" }> = {
  PENDING: { label: "Processing", variant: "secondary" },
  READY: { label: "Ready", variant: "success" },
  FAILED: { label: "Failed", variant: "destructive" },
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
