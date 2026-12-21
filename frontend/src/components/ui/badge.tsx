import * as React from "react";
import { cva, type VariantProps } from "class-variance-authority";
import { cn } from "@/lib/utils";

const badgeVariants = cva(
  "inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-medium",
  {
    variants: {
      variant: {
        default: "border-transparent bg-accent/15 text-accent-text",
        secondary: "border-subtle bg-muted text-secondary",
        success: "border-emerald-700/40 bg-emerald-500/15 text-emerald-500",
        warning: "border-amber-700/40 bg-amber-500/15 text-amber-500",
        destructive: "border-red-700/40 bg-red-500/15 text-red-500",
        outline: "border-strong text-muted-text",
      },
    },
    defaultVariants: {
      variant: "default",
    },
  }
);

export type BadgeProps = React.HTMLAttributes<HTMLSpanElement> &
  VariantProps<typeof badgeVariants>;

export function Badge({ className, variant, ...props }: BadgeProps) {
  return (
    <span className={cn(badgeVariants({ variant, className }))} {...props} />
  );
}
