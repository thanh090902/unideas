import Link from "next/link";
import { XCircle } from "lucide-react";
import { Button } from "@/components/ui/button";

export default function CheckoutCancelPage() {
  return (
    <div className="mx-auto flex max-w-lg flex-col items-center gap-4 px-4 py-24 text-center sm:px-6">
      <span className="flex size-16 items-center justify-center rounded-full bg-muted text-muted-foreground">
        <XCircle className="size-8" />
      </span>
      <h1 className="font-display text-2xl font-bold">Payment cancelled</h1>
      <p className="text-muted-foreground">
        You have not been charged. Your cart is still intact — feel free to try again anytime.
      </p>
      <Link href="/cart">
        <Button size="lg" className="mt-2">
          Back to cart
        </Button>
      </Link>
    </div>
  );
}
