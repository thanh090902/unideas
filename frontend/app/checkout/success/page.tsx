"use client";

import Link from "next/link";
import { CheckCircle2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useCart } from "@/components/CartProvider";
import { useEffect } from "react";

export default function CheckoutSuccessPage() {
  const { refresh } = useCart();

  useEffect(() => {
    // Webhook Stripe co the mat vai giay de xu ly xong - refresh gio hang de cap nhat UI.
    refresh();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <div className="mx-auto flex max-w-lg flex-col items-center gap-4 px-4 py-24 text-center sm:px-6">
      <span className="flex size-16 items-center justify-center rounded-full bg-success/15 text-success">
        <CheckCircle2 className="size-8" />
      </span>
      <h1 className="font-display text-2xl font-bold">Payment successful!</h1>
      <p className="text-muted-foreground">
        Your order is being processed. The course will appear under &quot;My Learning&quot; shortly.
      </p>
      <div className="mt-2 flex gap-3">
        <Link href="/my-learning">
          <Button size="lg">Go to My Learning</Button>
        </Link>
        <Link href="/orders">
          <Button variant="outline" size="lg">
            View orders
          </Button>
        </Link>
      </div>
    </div>
  );
}
