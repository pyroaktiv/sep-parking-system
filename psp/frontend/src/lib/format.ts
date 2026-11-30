const dateTime = new Intl.DateTimeFormat("sr-Latn-RS", {
  day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", second: "2-digit",
  timeZone: "Europe/Belgrade",
});

export function money(minor: number, currency: string): string {
  const value = new Intl.NumberFormat("sr-Latn-RS", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(minor / 100);
  return `${value} ${currency}`;
}

export const formatDateTime = (iso: string | null) => (iso ? dateTime.format(new Date(iso)) : "–");

export function countdown(ms: number): string {
  const total = Math.max(0, Math.floor(ms / 1000));
  const pad = (n: number) => n.toString().padStart(2, "0");
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}`;
}

export const statusLabel: Record<string, string> = {
  CREATED: "kreirana",
  PENDING: "u toku",
  SUCCESS: "uspešna",
  FAILED: "neuspešna",
  ERROR: "greška",
  EXPIRED: "istekla",
};

export const statusColor: Record<string, string> = {
  CREATED: "bg-secondary-background",
  PENDING: "bg-warning",
  SUCCESS: "bg-success text-white",
  FAILED: "bg-danger text-white",
  ERROR: "bg-danger text-white",
  EXPIRED: "bg-secondary-background",
};
