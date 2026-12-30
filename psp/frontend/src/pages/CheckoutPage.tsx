import { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { ErrorBox } from "@/components/Layout";
import { api, ApiError, post } from "@/api/client";
import type { CheckoutMethod, CheckoutView } from "@/api/types";
import { countdown, money } from "@/lib/format";

/**
 * Checkout (3.3): naziv prodavca, opis, iznos koji se ne može menjati, preostalo vreme i načini plaćanja
 * na koje je prodavac pretplaćen. Izbor je konačan; ponovni dolazak na link šalje kupca dalje.
 */
export function CheckoutPage() {
  const { id = "" } = useParams();
  const [view, setView] = useState<CheckoutView | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState<string | null>(null);

  const load = () =>
    api<CheckoutView>(`/api/checkout/${id}`)
      .then(setView)
      .catch((e) => setLoadError(e instanceof ApiError && e.status === 404 ? "Transakcija ne postoji." : "PSP trenutno nije dostupan."));

  useEffect(() => {
    load();
  }, [id]);

  // Izbor je već napravljen ili je transakcija završena: kupac odmah ide dalje.
  useEffect(() => {
    const target = view?.status === "PENDING" ? view.redirectUrl : view?.merchantUrl;
    if (target) window.location.assign(target);
  }, [view]);

  async function choose(method: CheckoutMethod) {
    setBusy(method.code);
    setError(null);
    try {
      const res = await post<{ redirectUrl: string }>(`/api/checkout/${id}/method`, { code: method.code });
      window.location.assign(res.redirectUrl);
    } catch (e) {
      setError(e);
      setBusy(null);
      load();
    }
  }

  async function cancel() {
    setBusy("cancel");
    try {
      const res = await post<{ redirectUrl: string }>(`/api/checkout/${id}/cancel`);
      window.location.assign(res.redirectUrl);
    } catch (e) {
      setError(e);
      setBusy(null);
      load();
    }
  }

  if (loadError) return <ErrorBox error={loadError} />;
  if (!view) return <p className="font-heading">Učitavanje…</p>;

  if (view.status === "PENDING" && !view.redirectUrl) {
    // Plug-in nije odgovorio: ista metoda se šalje ponovo (idempotentno), druga se ne nudi (O7).
    return (
      <Card>
        <CardHeader><CardTitle className="text-2xl">Plaćanje nije pokrenuto</CardTitle></CardHeader>
        <CardContent className="grid gap-4">
          <p>Način plaćanja trenutno nije odgovorio. Pokušajte ponovo.</p>
          <ErrorBox error={error} />
          <Button disabled={busy !== null} onClick={() => choose({ code: view.selectedMethod!, name: "", hasLogo: false })}>
            Pokušaj ponovo
          </Button>
          <Button variant="neutral" disabled={busy !== null} onClick={cancel}>Odustani</Button>
        </CardContent>
      </Card>
    );
  }
  if (view.status !== "CREATED") return <p className="font-heading">Preusmeravamo vas…</p>;

  return <CheckoutCard view={view} busy={busy} error={error} onChoose={choose} onCancel={cancel} onExpired={load} />;
}

function CheckoutCard({ view, busy, error, onChoose, onCancel, onExpired }: {
  view: CheckoutView;
  busy: string | null;
  error: unknown;
  onChoose: (m: CheckoutMethod) => void;
  onCancel: () => void;
  onExpired: () => void;
}) {
  const remaining = useRemaining(view.expiresAt);
  useEffect(() => {
    if (remaining <= 0) onExpired();
  }, [remaining <= 0]);

  return (
    <Card>
      <CardHeader className="grid-cols-[1fr_auto] items-center">
        <CardTitle className="text-2xl">Plaćanje</CardTitle>
        <span className="rounded-base border-2 border-border bg-main px-2 py-1 font-heading shadow-shadow">
          preostalo {countdown(remaining)}
        </span>
      </CardHeader>
      <CardContent className="grid gap-6">
        <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-2">
          <dt>Prodavac:</dt><dd className="font-heading">{view.merchantName}</dd>
          {view.description && (<><dt>Opis:</dt><dd>{view.description}</dd></>)}
          <dt>Iznos:</dt><dd className="text-2xl font-heading" aria-readonly="true">{money(view.amount, view.currency)}</dd>
        </dl>

        <div className="grid gap-3">
          <span className="font-heading">Izaberite način plaćanja:</span>
          {view.methods.length === 0 && <p>Prodavac trenutno nema dostupnih načina plaćanja.</p>}
          <div className="grid gap-3 sm:grid-cols-2">
            {view.methods.map((m) => (
              <Button key={m.code} size="lg" className="h-16 justify-start" disabled={busy !== null || remaining <= 0}
                      onClick={() => onChoose(m)}>
                {m.hasLogo && <MethodLogo code={m.code} />}
                {busy === m.code ? "Preusmeravanje…" : m.name}
              </Button>
            ))}
          </div>
        </div>

        <ErrorBox error={error} />
        <div className="flex justify-end">
          <Button variant="neutral" disabled={busy !== null} onClick={onCancel}>Odustani</Button>
        </div>
      </CardContent>
    </Card>
  );
}

function MethodLogo({ code }: { code: string }) {
  const [failed, setFailed] = useState(false);
  if (failed) return null;
  return <img src={`/api/checkout/methods/${code}/logo`} alt="" className="h-8 w-auto" onError={() => setFailed(true)} />;
}

function useRemaining(expiresAt: string): number {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  return new Date(expiresAt).getTime() - now;
}
