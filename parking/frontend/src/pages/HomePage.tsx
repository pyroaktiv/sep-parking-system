import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { buttonVariants } from "@/components/ui/button";
import { api } from "@/api/client";
import type { Order, Session } from "@/api/types";
import { ExtendButton } from "@/components/ExtendButton";
import { PageTitle, ZoneTag } from "@/components/Layout";
import { countdown, formatTime, money } from "@/lib/format";

function useNow() {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  return now;
}

export function HomePage() {
  const sessions = useQuery({
    queryKey: ["sessions", "active"],
    queryFn: () => api<Session[]>("/api/sessions/active"),
    refetchInterval: 30_000,
  });
  const pending = useQuery({
    queryKey: ["orders", "pending"],
    queryFn: () => api<Order[]>("/api/orders/pending"),
    refetchInterval: 5_000,
  });
  const now = useNow();

  return (
    <>
      <PageTitle action={<Link to="/parkiranje/novo" className={buttonVariants({ size: "lg" })}>+ Novo parkiranje</Link>}>
        Aktivne sesije
      </PageTitle>

      {pending.data?.map((o) => <PendingCard key={o.id} order={o} />)}

      {sessions.isLoading && <p>Učitavanje…</p>}
      {sessions.data?.length === 0 && (
        <div className="rounded-base border-2 border-dashed border-border bg-secondary-background p-8 text-center">
          <p className="text-lg font-heading">Trenutno nemate aktivnih sesija.</p>
        </div>
      )}
      <div className="grid gap-6 sm:grid-cols-2">
        {sessions.data?.map((s) => {
          const left = new Date(s.endsAt).getTime() - now;
          return (
            <div key={s.id} className="rounded-base border-2 border-border bg-secondary-background p-5 shadow-shadow">
              <div className="flex items-center gap-2">
                <ZoneTag name={s.zoneName} color={s.zoneColor} />
                <span className="font-heading">{s.plate}</span>
              </div>
              <p className="mt-4 text-sm uppercase">ističe za</p>
              <p className={`font-mono text-5xl font-bold ${left < 5 * 60_000 ? "text-danger" : ""}`}>{countdown(left)}</p>
              <p className="mt-2 text-sm">do {formatTime(s.endsAt)}</p>
              {s.extension && left > 0 && <ExtendButton sessionId={s.id} offer={s.extension} />}
            </div>
          );
        })}
      </div>
    </>
  );
}

function PendingCard({ order }: { order: Order }) {
  return (
    <div className="mb-6 flex flex-wrap items-center justify-between gap-4 rounded-base border-2 border-border bg-warning p-4 shadow-shadow">
      <div>
        <p className="font-heading text-lg">{order.type === "EXTENSION" ? "Plaćanje produženja u toku" : "Plaćanje u toku"}</p>
        <p className="text-sm">{order.zoneName} · {order.plate} · {money(order.amount, order.currency)}</p>
        {order.checkoutUrl && <p className="text-sm">Rok za plaćanje: {formatTime(order.expiresAt)}</p>}
      </div>
      {order.checkoutUrl ? (
        <a href={order.checkoutUrl} className={buttonVariants({ variant: "neutral" })}>Nastavi plaćanje</a>
      ) : (
        <span className="font-heading">Čekamo potvrdu plaćanja…</span>
      )}
    </div>
  );
}
