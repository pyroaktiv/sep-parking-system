export function money(minor: number, currency: string): string {
  const value = new Intl.NumberFormat("sr-Latn-RS", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(minor / 100);
  return `${value} ${currency}`;
}

export function formatRate(rate: number): string {
  return new Intl.NumberFormat("sr-Latn-RS", { minimumFractionDigits: 4, maximumFractionDigits: 4 }).format(rate);
}

export function countdown(ms: number): string {
  const total = Math.max(0, Math.floor(ms / 1000));
  const pad = (n: number) => n.toString().padStart(2, "0");
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}`;
}

export function failureText(reason: string | null): string {
  switch (reason) {
    case "INSUFFICIENT_FUNDS": return "Nedovoljno sredstava na računu.";
    case "INVALID_CARD": return "Podaci o kartici nisu ispravni.";
    case "EXPIRED_CARD": return "Kartica je istekla.";
    case "UNSUPPORTED_CURRENCY": return "Valuta plaćanja nije podržana za ovu karticu.";
    case "CANCELLED": return "Plaćanje je otkazano.";
    default: return "Plaćanje nije uspelo.";
  }
}
