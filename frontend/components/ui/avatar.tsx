import { cn } from "@/lib/utils";
import { initials } from "@/lib/utils";

function Avatar({ name, className }: { name: string; className?: string }) {
  return (
    <div
      className={cn(
        "flex size-9 shrink-0 items-center justify-center rounded-full bg-primary/15 font-display text-sm font-semibold text-primary",
        className
      )}
    >
      {initials(name) || "?"}
    </div>
  );
}

export { Avatar };
