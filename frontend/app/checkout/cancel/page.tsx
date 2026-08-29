import Link from "next/link";
import { XCircle } from "lucide-react";
import { Button } from "@/components/ui/button";

export default function CheckoutCancelPage() {
  return (
    <div className="mx-auto flex max-w-lg flex-col items-center gap-4 px-4 py-24 text-center sm:px-6">
      <span className="flex size-16 items-center justify-center rounded-full bg-muted text-muted-foreground">
        <XCircle className="size-8" />
      </span>
      <h1 className="font-display text-2xl font-bold">Thanh toán đã bị huỷ</h1>
      <p className="text-muted-foreground">
        Không có khoản phí nào được tính. Giỏ hàng của bạn vẫn được giữ nguyên, bạn có thể thử lại bất cứ lúc nào.
      </p>
      <Link href="/cart">
        <Button size="lg" className="mt-2">
          Quay lại giỏ hàng
        </Button>
      </Link>
    </div>
  );
}
