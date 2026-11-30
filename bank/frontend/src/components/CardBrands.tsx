import type { Brand } from "@/lib/card";
import { cn } from "@/lib/utils";

const BRANDS: { brand: Brand; label: string; className: string }[] = [
  { brand: "VISA", label: "VISA", className: "bg-[#1a1f71] text-white italic" },
  { brand: "MASTERCARD", label: "Mastercard", className: "bg-[#eb001b] text-white" },
  { brand: "DINACARD", label: "DinaCard", className: "bg-[#0b5ea8] text-white" },
];

export function CardBrands({ active }: { active: Brand | null }) {
  return (
    <div className="flex flex-wrap gap-2" aria-label="Prihvaćene kartice">
      {BRANDS.map((b) => (
        <span
          key={b.brand}
          className={cn(
            "rounded-base border-2 border-border px-2 py-0.5 text-sm font-heading transition-all",
            b.className,
            active && active !== b.brand && "opacity-30",
            active === b.brand && "shadow-shadow",
          )}
        >
          {b.label}
        </span>
      ))}
    </div>
  );
}
