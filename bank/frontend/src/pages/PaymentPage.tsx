import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { useParams } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { CardBrands } from "@/components/CardBrands";
import { QrPayment } from "@/components/QrPayment";
import { ErrorBox } from "@/components/Layout";
import { ApiError, cancelPayment, getPayment, payWithCard, type PaymentPage as Page, type PaymentResult } from "@/api/client";
import { brandOf, digitsOnly, expiryError, formatExpiry, formatPan, luhnValid } from "@/lib/card";
import { countdown, failureText, formatRate, money } from "@/lib/format";

interface Charge {
  amount: number;
  currency: string;
  chargedAmount: number | null;
  chargedCurrency: string | null;
  exchangeRate: number | null;
}

export function PaymentPage() {
  const { paymentId = "" } = useParams();
  const [page, setPage] = useState<Page | null>(null);
  const [result, setResult] = useState<PaymentResult | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);

  useEffect(() => {
    getPayment(paymentId)
      .then(setPage)
      .catch((e) => setLoadError(e instanceof ApiError && e.status === 404 ? "Zahtev za plaćanje ne postoji." : "Banka trenutno nije dostupna."));
  }, [paymentId]);

  if (loadError) return <Centered><ErrorBox message={loadError} /></Centered>;
  if (!page) return <Centered><p className="font-heading">Učitavanje…</p></Centered>;

  if (result) return <ResultCard status={result.status} reason={result.failureReason} redirectUrl={result.redirectUrl} charge={result} />;
  if (page.status !== "CREATED" && page.redirectUrl) {
    return <ResultCard status={page.status} reason={null} redirectUrl={page.redirectUrl} charge={page} />;
  }
  if (page.method === "QR") {
    return <QrPayment page={page} onUpdate={setPage} onResult={setResult} />;
  }
  if (page.method !== "CARD") {
    return <Centered><ErrorBox message="Ovaj način plaćanja nije podržan na ovoj stranici." /></Centered>;
  }
  return <CardPaymentForm page={page} onResult={setResult} onExpired={() => getPayment(paymentId).then(setPage)} />;
}

function CardPaymentForm({ page, onResult, onExpired }: { page: Page; onResult: (r: PaymentResult) => void; onExpired: () => void }) {
  const [pan, setPan] = useState("");
  const [name, setName] = useState("");
  const [expiry, setExpiry] = useState("");
  const [cvv, setCvv] = useState("");
  const [touched, setTouched] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const remaining = useRemaining(page.expiresAt);

  useEffect(() => {
    if (remaining <= 0) onExpired();
  }, [remaining <= 0]);

  const panDigits = digitsOnly(pan);
  const panError = luhnValid(panDigits) ? null : "Broj kartice nije ispravan.";
  const expError = expiryError(expiry);
  const cvvError = /^\d{3}$/.test(cvv) ? null : "CVV ima 3 cifre.";
  const nameError = name.trim() ? null : "Unesite ime sa kartice.";
  const valid = !panError && !expError && !cvvError && !nameError;

  async function submit(e: FormEvent) {
    e.preventDefault();
    setTouched(true);
    if (!valid || busy) return;
    setBusy(true);
    setError(null);
    try {
      onResult(await payWithCard(page.paymentId, { pan: panDigits, cardholderName: name.trim(), expiry, cvv }));
    } catch (err) {
      setError(err instanceof ApiError && err.status === 409 ? "Plaćanje je već u obradi." : "Plaćanje trenutno nije moguće.");
      setBusy(false);
    }
  }

  async function cancel() {
    setBusy(true);
    try {
      onResult(await cancelPayment(page.paymentId));
    } catch {
      setError("Otkazivanje trenutno nije moguće.");
      setBusy(false);
    }
  }

  return (
    <div className="mx-auto max-w-md">
      <Card>
        <CardHeader>
          <CardTitle className="text-2xl">Plaćanje karticom</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="mb-5 grid gap-1 rounded-base border-2 border-border bg-main p-4 shadow-shadow">
            <span className="text-sm">Primalac: <b className="font-heading">{page.merchantName}</b></span>
            <span className="text-sm">Iznos</span>
            <span className="text-3xl font-heading" aria-readonly="true">{money(page.amount, page.currency)}</span>
            <span className="text-sm">Preostalo vreme: <b className="font-heading">{countdown(remaining)}</b></span>
          </div>

          <form onSubmit={submit} className="grid gap-4" autoComplete="off" noValidate>
            <CardBrands active={brandOf(panDigits)} />

            <FieldBlock id="pan" label="Broj kartice" error={touched ? panError : null}>
              <Input id="pan" inputMode="numeric" autoComplete="cc-number" placeholder="4111 1111 1111 1111"
                     value={pan} onChange={(e) => setPan(formatPan(e.target.value))} />
            </FieldBlock>

            <FieldBlock id="name" label="Ime vlasnika kartice" error={touched ? nameError : null}>
              <Input id="name" autoComplete="cc-name" placeholder="PETAR PETROVIC"
                     value={name} onChange={(e) => setName(e.target.value.toUpperCase())} />
            </FieldBlock>

            <div className="grid grid-cols-2 gap-4">
              <FieldBlock id="expiry" label="Važi do (MM/YY)" error={touched ? expError : null}>
                <Input id="expiry" inputMode="numeric" autoComplete="cc-exp" placeholder="12/29"
                       value={expiry} onChange={(e) => setExpiry(formatExpiry(e.target.value))} />
              </FieldBlock>
              <FieldBlock id="cvv" label="CVV" error={touched ? cvvError : null}>
                <Input id="cvv" type="password" inputMode="numeric" autoComplete="cc-csc" placeholder="•••"
                       value={cvv} onChange={(e) => setCvv(digitsOnly(e.target.value).slice(0, 3))} />
              </FieldBlock>
            </div>

            <ErrorBox message={error} />
            <Button type="submit" disabled={busy || remaining <= 0}>Plati {money(page.amount, page.currency)}</Button>
            <Button type="button" variant="neutral" disabled={busy} onClick={cancel}>Odustani</Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}

function ResultCard({ status, reason, redirectUrl, charge }: { status: string; reason: string | null; redirectUrl: string; charge: Charge }) {
  useEffect(() => {
    const t = setTimeout(() => window.location.assign(redirectUrl), 3000);
    return () => clearTimeout(t);
  }, [redirectUrl]);

  const success = status === "SUCCESS";
  const text = success ? "Plaćanje je uspešno." : status === "EXPIRED" ? "Rok za plaćanje je istekao." : failureText(reason);
  return (
    <div className="mx-auto max-w-md">
      <Card className={success ? "bg-success text-white" : "bg-danger text-white"}>
        <CardHeader><CardTitle className="text-2xl">{success ? "Uspešno" : "Neuspešno"}</CardTitle></CardHeader>
        <CardContent className="grid gap-4">
          <p className="font-heading">{text}</p>
          {success && charge.chargedAmount !== null && charge.chargedCurrency !== null && (
            <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
              <dt>Iznos plaćanja</dt>
              <dd className="text-right font-heading">{money(charge.amount, charge.currency)}</dd>
              <dt>Zaduženo sa računa</dt>
              <dd className="text-right font-heading">{money(charge.chargedAmount, charge.chargedCurrency)}</dd>
              {charge.chargedCurrency !== charge.currency && charge.exchangeRate !== null && (
                <>
                  <dt>Kurs</dt>
                  <dd className="text-right font-heading">{rateText(charge.currency, charge.chargedCurrency, charge.exchangeRate)}</dd>
                </>
              )}
            </dl>
          )}
          <Button variant="neutral" onClick={() => window.location.assign(redirectUrl)}>Nazad na prodavca</Button>
        </CardContent>
      </Card>
    </div>
  );
}

function rateText(from: string, to: string, rate: number): string {
  return rate < 1 ? `1 ${to} = ${formatRate(1 / rate)} ${from}` : `1 ${from} = ${formatRate(rate)} ${to}`;
}

function FieldBlock({ id, label, error, children }: { id: string; label: string; error: string | null; children: ReactNode }) {
  return (
    <div className="grid gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      {children}
      {error && <span className="text-sm font-heading text-danger">{error}</span>}
    </div>
  );
}

function Centered({ children }: { children: ReactNode }) {
  return <div className="mx-auto max-w-md">{children}</div>;
}

function useRemaining(expiresAt: string): number {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  return new Date(expiresAt).getTime() - now;
}
