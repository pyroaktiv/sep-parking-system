export function money(minor: number, currency: string): string {
  const value = new Intl.NumberFormat("sr-Latn-RS", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(minor / 100);
  return `${value} ${currency}`;
}

export function account(n: string): string {
  return n.length === 18 ? `${n.slice(0, 3)}-${n.slice(3, 16)}-${n.slice(16)}` : n;
}

export function countdown(ms: number): string {
  const total = Math.max(0, Math.floor(ms / 1000));
  const pad = (n: number) => n.toString().padStart(2, "0");
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}`;
}

export function errorText(code: string): string {
  switch (code) {
    case "BAD_CREDENTIALS": return "Pogrešno korisničko ime ili lozinka.";
    case "NETWORK": return "Banka nije dostupna. Proverite vezu.";
    case "INVALID_QR": return "Ovo nije ispravan IPS QR kod.";
    case "UNKNOWN_PAYMENT": return "Kod ne pripada nijednom zahtevu za plaćanje u našoj banci.";
    case "QR_MISMATCH": return "Podaci u kodu se ne poklapaju sa zahtevom za plaćanje.";
    case "EXPIRED": return "Rok za plaćanje je istekao.";
    case "ALREADY_PAID": return "Ovaj zahtev je već plaćen.";
    case "CANCELLED": return "Kupac je otkazao plaćanje.";
    case "INSUFFICIENT_FUNDS": return "Nemate dovoljno sredstava na izabranom računu.";
    case "UNSUPPORTED_CURRENCY": return "Sa ovog računa se ne može platiti u dinarima.";
    case "ACCOUNT_NOT_FOUND": return "Račun nije pronađen.";
    case "CONCURRENT_UPDATE": return "Zahtev je u međuvremenu promenjen. Skenirajte kod ponovo.";
    default: return "Plaćanje trenutno nije moguće.";
  }
}
