const time = new Intl.DateTimeFormat("sr-Latn-RS", { hour: "2-digit", minute: "2-digit", timeZone: "Europe/Belgrade" });
const dateTime = new Intl.DateTimeFormat("sr-Latn-RS", {
  day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", timeZone: "Europe/Belgrade",
});

export function money(minor: number, currency: string): string {
  const value = new Intl.NumberFormat("sr-Latn-RS", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(minor / 100);
  return `${value} ${currency}`;
}

export const formatTime = (iso: string) => time.format(new Date(iso));
export const formatDateTime = (iso: string) => dateTime.format(new Date(iso));

export function duration(minutes: number): string {
  if (minutes < 60) return `${minutes} min`;
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return m ? `${h} h ${m} min` : `${h} h`;
}

export function countdown(ms: number): string {
  const total = Math.max(0, Math.floor(ms / 1000));
  const pad = (n: number) => n.toString().padStart(2, "0");
  return `${pad(Math.floor(total / 3600))}:${pad(Math.floor((total % 3600) / 60))}:${pad(total % 60)}`;
}

export function failureText(reason: string | null): string {
  switch (reason) {
    case "INSUFFICIENT_FUNDS": return "Nedovoljno sredstava na računu.";
    case "DECLINED": return "Banka je odbila plaćanje.";
    case "INVALID_CARD": return "Podaci o kartici nisu ispravni.";
    case "CANCELLED": return "Plaćanje je otkazano.";
    case "EXPIRED": return "Rok za plaćanje je istekao.";
    case "ERROR": return "Greška u obradi plaćanja.";
    case "PSP_UNAVAILABLE": return "Servis za plaćanje nije bio dostupan.";
    case "AMOUNT_MISMATCH": return "Naplaćeni iznos ne odgovara nalogu.";
    case "CONFIRMED_TOO_LATE": return "Potvrda plaćanja stigla je tek pošto je plaćeno vreme prošlo.";
    default: return reason ?? "Plaćanje nije uspelo.";
  }
}
