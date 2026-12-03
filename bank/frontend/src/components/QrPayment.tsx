import { useEffect, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { ErrorBox } from "@/components/Layout";
import { cancelPayment, getPayment, getQr, type PaymentPage, type PaymentResult, type QrPage } from "@/api/client";
import { countdown, money } from "@/lib/format";

const POLL_MS = 2500;

export function QrPayment({ page, onUpdate, onResult }: {
  page: PaymentPage;
  onUpdate: (page: PaymentPage) => void;
  onResult: (result: PaymentResult) => void;
}) {
  const [qr, setQr] = useState<QrPage | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const remaining = useRemaining(page.expiresAt);

  useEffect(() => {
    getQr(page.paymentId).then(setQr).catch(() => setError("QR kod trenutno nije dostupan."));
  }, [page.paymentId]);

  useEffect(() => {
    const check = () =>
      getPayment(page.paymentId)
        .then((p) => p.status !== "CREATED" && onUpdate(p))
        .catch(() => undefined);
    const t = setInterval(check, POLL_MS);
    return () => clearInterval(t);
  }, [page.paymentId]);

  useEffect(() => {
    if (remaining <= 0) getPayment(page.paymentId).then(onUpdate).catch(() => undefined);
  }, [remaining <= 0]);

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
          <CardTitle className="text-2xl">Plaćanje IPS QR kodom</CardTitle>
        </CardHeader>
        <CardContent className="grid gap-5">
          <div className="grid gap-1 rounded-base border-2 border-border bg-main p-4 shadow-shadow">
            <span className="text-sm">Primalac: <b className="font-heading">{page.merchantName}</b></span>
            {qr && <span className="text-sm">Račun: <b className="font-heading">{formatAccount(qr.accountNumber)}</b></span>}
            <span className="text-sm">Iznos</span>
            <span className="text-3xl font-heading" aria-readonly="true">
              {qr ? money(qr.chargedAmount, qr.chargedCurrency) : money(page.amount, page.currency)}
            </span>
            {qr && qr.currency !== qr.chargedCurrency && qr.exchangeRate !== null && (
              <span className="text-sm">
                {money(qr.amount, qr.currency)} po kursu 1 {qr.currency} = {formatRate(qr.exchangeRate)} RSD
              </span>
            )}
            <span className="text-sm">Preostalo vreme: <b className="font-heading">{countdown(remaining)}</b></span>
          </div>

          {qr && (
            <div className="grid justify-items-center gap-3">
              <div className="rounded-base border-4 border-border bg-white p-4 shadow-shadow">
                <QRCodeSVG value={qr.payload} size={240} level="M" marginSize={0} title="IPS QR kod za plaćanje" />
              </div>
              <p className="text-center text-sm">
                Otvorite mobilnu aplikaciju banke, izaberite „Skeniraj i plati” i skenirajte kod.
                Ova stranica će vas sama vratiti prodavcu kada uplata bude izvršena.
              </p>
              <p className="font-heading text-sm" aria-live="polite">Čekamo uplatu…</p>
            </div>
          )}

          <ErrorBox message={error} />
          <Button type="button" variant="neutral" disabled={busy || remaining <= 0} onClick={cancel}>Odustani</Button>
        </CardContent>
      </Card>
    </div>
  );
}

function formatAccount(n: string): string {
  return `${n.slice(0, 3)}-${n.slice(3, 16)}-${n.slice(16)}`;
}

function formatRate(rate: number): string {
  return new Intl.NumberFormat("sr-Latn-RS", { minimumFractionDigits: 4, maximumFractionDigits: 4 }).format(rate);
}

function useRemaining(expiresAt: string): number {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  return new Date(expiresAt).getTime() - now;
}
