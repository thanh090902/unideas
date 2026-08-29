"use client";

import { useEffect, useState, use as usePromise } from "react";
import { ordersApi } from "@/lib/api/orders";
import { useRequireRole } from "@/hooks/useRequireRole";
import { OrderStatusBadge } from "@/components/StatusBadge";
import { Skeleton } from "@/components/ui/skeleton";
import { Separator } from "@/components/ui/separator";
import { formatDate, formatMoney } from "@/lib/utils";
import type { OrderDetailResponse } from "@/lib/types";

export default function OrderDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = usePromise(params);
  const { ready } = useRequireRole();
  const [order, setOrder] = useState<OrderDetailResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    if (!ready) return;
    ordersApi
      .detail(id)
      .then(setOrder)
      .finally(() => setIsLoading(false));
  }, [ready, id]);

  if (!ready || isLoading) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  if (!order) {
    return <div className="mx-auto max-w-2xl px-4 py-16 text-center sm:px-6">Không tìm thấy đơn hàng.</div>;
  }

  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <div className="flex items-center justify-between">
        <h1 className="font-display text-2xl font-bold">Chi tiết đơn hàng</h1>
        <OrderStatusBadge status={order.status} />
      </div>
      <p className="mt-1 font-mono text-sm text-muted-foreground">#{order.orderId}</p>
      <p className="mt-1 text-sm text-muted-foreground">Đặt ngày {formatDate(order.createdAt)}</p>
      {order.paidAt && <p className="text-sm text-muted-foreground">Thanh toán ngày {formatDate(order.paidAt)}</p>}

      <Separator className="my-6" />

      <ul className="flex flex-col gap-3">
        {order.items.map((item, idx) => (
          <li key={idx} className="flex items-center justify-between text-sm">
            <span>{item.courseTitle}</span>
            <span className="font-medium">{formatMoney(item.unitPrice, order.currency)}</span>
          </li>
        ))}
      </ul>

      <Separator className="my-6" />

      <div className="flex items-center justify-between">
        <span className="font-display text-lg font-semibold">Tổng cộng</span>
        <span className="font-display text-lg font-bold">{formatMoney(order.totalAmount, order.currency)}</span>
      </div>
    </div>
  );
}
