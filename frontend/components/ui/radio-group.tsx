import * as React from "react";
import { cn } from "@/lib/utils";

export type RadioOption = { value: string; label: string; description?: string };

function RadioGroup({
  name,
  value,
  onChange,
  options,
  className,
}: {
  name: string;
  value: string;
  onChange: (value: string) => void;
  options: RadioOption[];
  className?: string;
}) {
  return (
    <div className={cn("flex flex-col gap-2 sm:flex-row sm:gap-3", className)}>
      {options.map((opt) => {
        const isActive = opt.value === value;
        return (
          <label
            key={opt.value}
            className={cn(
              "flex flex-1 cursor-pointer items-start gap-2.5 rounded-lg border px-3.5 py-2.5 transition-colors",
              isActive ? "border-primary bg-accent" : "border-input hover:bg-muted"
            )}
          >
            <span className="relative mt-0.5 flex size-4 shrink-0 items-center justify-center rounded-full border border-input">
              <input
                type="radio"
                name={name}
                value={opt.value}
                checked={isActive}
                onChange={() => onChange(opt.value)}
                className="peer absolute inset-0 size-full cursor-pointer appearance-none"
              />
              <span className="size-2 scale-0 rounded-full bg-primary transition-transform peer-checked:scale-100" />
            </span>
            <span>
              <span className="block text-sm font-medium">{opt.label}</span>
              {opt.description && <span className="block text-xs text-muted-foreground">{opt.description}</span>}
            </span>
          </label>
        );
      })}
    </div>
  );
}

export { RadioGroup };
