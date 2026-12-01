import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { ErrorBox } from "@/components/Layout";
import { api, ApiError } from "@/api/client";
import type { ReturnView } from "@/api/types";

const POLL_MS = 2_000;
const GIVE_UP_MS = 30_000;

/**
 * Povratak sa banke (…/checkout/povratak?paymentId=…). Kupac često stigne pre callback-a banke, pa
 * stranica ne veruje samom povratku: proverava status svake 2 sekunde i preusmerava kada postane
 * konačan. Posle 30 sekundi kupac ide na ERROR_URL; stranica prodavca i tada čeka potvrdu iz svoje baze.
 */
export function ReturnPage() {
  const [params] = useSearchParams();
  const paymentId = params.get("paymentId");
  const [error, setError] = useState<string | null>(paymentId ? null : "Nedostaje oznaka plaćanja.");

  useEffect(() => {
    if (!paymentId) return;
    const started = Date.now();
    let errorUrl: string | null = null;
    let timer: ReturnType<typeof setTimeout>;

    const check = async () => {
      try {
        const view = await api<ReturnView>(`/api/checkout/return?paymentId=${encodeURIComponent(paymentId)}`);
        errorUrl = view.errorUrl;
        if (view.merchantUrl) {
          window.location.assign(view.merchantUrl);
          return;
        }
      } catch (e) {
        if (e instanceof ApiError && e.status === 404) {
          setError("Plaćanje nije pronađeno.");
          return;
        }
      }
      if (Date.now() - started >= GIVE_UP_MS) {
        if (errorUrl) window.location.assign(errorUrl);
        else setError("Status plaćanja trenutno nije dostupan. Proverite stanje kod prodavca.");
        return;
      }
      timer = setTimeout(check, POLL_MS);
    };

    check();
    return () => clearTimeout(timer);
  }, [paymentId]);

  if (error) return <ErrorBox error={error} />;
  return (
    <Card>
      <CardHeader><CardTitle className="text-2xl">Obrađujemo plaćanje…</CardTitle></CardHeader>
      <CardContent>
        <p>Čekamo potvrdu od banke. Ne zatvarajte stranicu, uskoro vas vraćamo na prodavca.</p>
      </CardContent>
    </Card>
  );
}
