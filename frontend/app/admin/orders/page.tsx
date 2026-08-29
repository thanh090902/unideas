"use client";

import { useEffect, useState } from "react";
import { ClipboardList } from "lucide-react";
import { ordersApi } from "@/lib/api/orders";
import { useRequireRole } from "@/hooks/useRequireRole";
import { OrderStatusBadge } from "@/components/StatusBadge";
import { Card, CardContent } from "@/components/ui/card";
import { Select } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { AdminNav } from "@/components/AdminNav";
import { formatDate, formatMoney } from "@/lib/utils";
import type { OrderStatus, OrderSummaryResponse } from "@/lib/types";

const STATUSES: OrderStatus[] = ["PENDING", "PAID", "FAILED", "CANCELLED", "REFUNDED"];

export default function AdminOrdersPage() {
  const { ready } = useRequireRole(["ADMIN"]);
  const [orders, setOrders] = useState<OrderSummaryResponse[]>([]);
  const [status, setStatus] = useState<OrderStatus | "">("");
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    if (!ready) return;
    setIsLoading(true);
    ordersApi
      .adminList(status || undefined, 0, 50)
      .then((res) => setOrders(res.content))
      .finally(() => setIsLoading(false));
  }, [ready, status]);

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-4xl px-4 py-10 sm:px-6">
      <AdminNav />
      <div className="flex items-center justify-between">
        <h1 className="font-display text-2xl font-bold">Toàn bộ đơn hàng</h1>
        <Select value={status} onChange={(e) => setStatus(e.target.value as OrderStatus | "")} className="w-48">
          <option value="">Tất cả trạng thái</option>
          {STATUSES.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </Select>
      </div>

      {isLoading ? (
        <div className="mt-6 flex flex-col gap-3">
          <Skeleton className="h-16 w-full" />
          <Skeleton className="h-16 w-full" />
        </div>
      ) : orders.length === 0 ? (
        <div className="mt-6">
          <EmptyState icon={ClipboardList} title="Không có đơn hàng nào" />
        </div>
      ) : (
        <div className="mt-6 flex flex-col gap-3">
          {orders.map((order) => (
            <Card key={order.orderId}>
              <CardContent className="flex items-center justify-between gap-4 p-5">
                <div>
                  <p className="font-mono text-xs text-muted-foreground">#{order.orderId.slice(0, 8)}</p>
                  <p className="mt-1 text-sm text-muted-foreground">{formatDate(order.createdAt)}</p>
                </div>
                <div className="flex items-center gap-4">
                  <p className="font-display font-bold">{formatMoney(order.totalAmount, order.currency)}</p>
                  <OrderStatusBadge status={order.status} />
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
