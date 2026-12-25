"use client";

import { Star } from "lucide-react";
import { cn } from "@/lib/utils";

// Read-only (displays avg rating) - used on the course card/detail page. For the "selectable stars"
// version see StarPicker below (used in RateCourseForm).
export function RatingStars({
  value,
  size = "sm",
  className,
}: {
  value: number;
  size?: "sm" | "md";
  className?: string;
}) {
  const starSize = size === "md" ? "size-5" : "size-3.5";
  return (
    <div className={cn("flex items-center gap-0.5", className)}>
      {[1, 2, 3, 4, 5].map((star) => (
        <Star
          key={star}
          className={cn(
            starSize,
            star <= Math.round(value) ? "fill-primary text-primary" : "fill-none text-muted-foreground/40"
          )}
        />
      ))}
    </div>
  );
}

export function StarPicker({
  value,
  onChange,
}: {
  value: number;
  onChange: (next: number) => void;
}) {
  return (
    <div className="flex items-center gap-1">
      {[1, 2, 3, 4, 5].map((star) => (
        <button
          key={star}
          type="button"
          onClick={() => onChange(star)}
          aria-label={`${star} star${star === 1 ? "" : "s"}`}
          className="rounded p-0.5 transition-transform hover:scale-110"
        >
          <Star className={cn("size-7", star <= value ? "fill-primary text-primary" : "fill-none text-muted-foreground/40")} />
        </button>
      ))}
    </div>
  );
}
