"use client";

import { useState } from "react";
import Link from "next/link";
import toast from "react-hot-toast";
import { ShoppingCart, Trash2, Loader2 } from "lucide-react";
import { cartApi } from "@/lib/api/cart";
import { ordersApi } from "@/lib/api/orders";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useCart } from "@/components/CartProvider";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { formatMoney } from "@/lib/utils";

export default function CartPage() {
  const { ready } = useRequireRole(["STUDENT"]);
  const { cart, isLoading, refresh } = useCart();
  const [removingId, setRemovingId] = useState<string | null>(null);
  const [isCheckingOut, setIsCheckingOut] = useState(false);

  async function handleRemove(courseId: string) {
    setRemovingId(courseId);
    try {
      await cartApi.removeItem(courseId);
      await refresh();
      toast.success("Removed from cart");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not remove item"));
    } finally {
      setRemovingId(null);
    }
  }

  async function handleCheckout() {
    setIsCheckingOut(true);
    try {
      const res = await ordersApi.checkout();
      window.location.href = res.checkoutUrl;
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not start checkout. Check the Stripe configuration."));
    } finally {
      setIsCheckingOut(false);
    }
  }

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
      <h1 className="font-display text-2xl font-bold">Your cart</h1>

      {isLoading ? (
        <div className="mt-6 flex flex-col gap-3">
          <Skeleton className="h-20 w-full" />
          <Skeleton className="h-20 w-full" />
        </div>
      ) : !cart || cart.items.length === 0 ? (
        <div className="mt-6">
          <EmptyState
            icon={ShoppingCart}
            title="Your cart is empty"
            description="Browse courses and add some to your cart to get started."
            action={
              <Link href="/">
                <Button variant="outline">Browse courses</Button>
              </Link>
            }
          />
        </div>
      ) : (
        <>
          <ul className="mt-6 flex flex-col gap-3">
            {cart.items.map((item) => (
              <li
                key={item.courseId}
                className="flex items-center gap-4 rounded-xl border border-border bg-card p-4"
              >
                <div className="flex-1">
                  <p className="font-medium">{item.courseTitle}</p>
                  <p className="text-sm text-muted-foreground">{formatMoney(item.unitPrice, cart.currency)}</p>
                </div>
                <Button
                  variant="ghost"
                  size="icon"
                  disabled={removingId === item.courseId}
                  onClick={() => handleRemove(item.courseId)}
                  aria-label="Remove from cart"
                >
                  {removingId === item.courseId ? (
                    <Loader2 className="size-4 animate-spin" />
                  ) : (
                    <Trash2 className="size-4 text-destructive" />
                  )}
                </Button>
              </li>
            ))}
          </ul>

          <div className="mt-6 flex items-center justify-between rounded-xl border border-border bg-card p-5">
            <div>
              <p className="text-sm text-muted-foreground">Total</p>
              <p className="font-display text-2xl font-bold">{formatMoney(cart.totalAmount, cart.currency)}</p>
            </div>
            <Button size="lg" disabled={isCheckingOut} onClick={handleCheckout}>
              {isCheckingOut && <Loader2 className="size-4 animate-spin" />}
              Checkout
            </Button>
          </div>
        </>
      )}
    </div>
  );
}
