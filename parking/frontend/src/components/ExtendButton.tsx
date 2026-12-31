import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { ErrorBox } from "@/components/Layout";
import { ApiError, post } from "@/api/client";
import type { ExtensionOffer } from "@/api/types";
import { duration, money } from "@/lib/format";

export function ExtendButton({ sessionId, offer }: { sessionId: string; offer: ExtensionOffer }) {
  const qc = useQueryClient();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  async function extend() {
    setBusy(true);
    setError(null);
    try {
      const res = await post<{ orderId: string; checkoutUrl: string }>(`/api/sessions/${sessionId}/extension`, {
        displayedAmount: offer.amount, currency: offer.currency,
      });
      window.location.assign(res.checkoutUrl);
    } catch (e) {
      setError(e instanceof ApiError ? e : new ApiError(0, "NETWORK", "Server nije dostupan."));
      setBusy(false);
      qc.invalidateQueries({ queryKey: ["sessions", "active"] });
      qc.invalidateQueries({ queryKey: ["orders", "pending"] });
    }
  }

  return (
    <div className="mt-4 grid gap-3">
      <Button onClick={extend} disabled={busy}>
        {busy ? "Preusmeravanje…" : `Produži za ${duration(offer.minutes)} · ${money(offer.amount, offer.currency)}`}
      </Button>
      {error && <ErrorBox error={error} />}
    </div>
  );
}
