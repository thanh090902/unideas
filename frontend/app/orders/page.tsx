"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { ClipboardList } from "lucide-react";
import { ordersApi } from "@/lib/api/orders";
import { useRequireRole } from "@/hooks/useRequireRole";
import { OrderStatusBadge } from "@/components/StatusBadge";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { Button } from "@/components/ui/button";
import { formatDate, formatMoney } from "@/lib/utils";
import type { OrderSummaryResponse } from "@/lib/types";

export default function OrdersPage() {
  const { ready } = useRequireRole(["STUDENT"]);
  const [orders, setOrders] = useState<OrderSummaryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    if (!ready) return;
    ordersApi
      .mine(0, 50)
      .then((res) => setOrders(res.content))
      .finally(() => setIsLoading(false));
  }, [ready]);

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
      <h1 className="font-display text-2xl font-bold">Đơn hàng của tôi</h1>

      {isLoading ? (
        <div className="mt-6 flex flex-col gap-3">
          <Skeleton className="h-20 w-full" />
          <Skeleton className="h-20 w-full" />
        </div>
      ) : orders.length === 0 ? (
        <div className="mt-6">
          <EmptyState
            icon={ClipboardList}
            title="Chưa có đơn hàng nào"
            action={
              <Link href="/">
                <Button variant="outline">Khám phá khoá học</Button>
              </Link>
            }
          />
        </div>
      ) : (
        <div className="mt-6 flex flex-col gap-3">
          {orders.map((order) => (
            <Link key={order.orderId} href={`/orders/${order.orderId}`}>
              <Card className="transition-shadow hover:shadow-md">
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
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
