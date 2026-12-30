import type React from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { buttonVariants } from "@/components/ui/button";
import { api } from "@/api/client";
import type { Order } from "@/api/types";
import { PageTitle, ZoneTag } from "@/components/Layout";
import { failureText, formatDateTime, formatTime, money } from "@/lib/format";

export function PaymentResultPage() {
  const { ishod } = useParams();
  const [params] = useSearchParams();
  const orderId = params.get("merchantOrderId");

  const order = useQuery({
    queryKey: ["order", orderId],
    queryFn: () => api<Order>(`/api/orders/${orderId}`),
    enabled: !!orderId,
    refetchInterval: (q) => (q.state.data?.status === "PENDING" ? 2000 : false),
  });

  if (!orderId) return <p>Nedostaje oznaka naloga.</p>;
  if (order.isLoading) return <p>Učitavanje…</p>;
  if (order.error || !order.data) return <p>Nalog nije pronađen.</p>;

  const o = order.data;
  const extension = o.type === "EXTENSION";
  return (
    <div className="mx-auto max-w-xl">
      {o.status === "PENDING" && (
        <>
          <PageTitle>Čekamo potvrdu plaćanja…</PageTitle>
          <Box color="bg-warning">
            <p>Čim servis za plaćanje potvrdi uplatu, sesija će biti {extension ? "produžena" : "aktivirana"}.</p>
            {ishod === "greska" && <p className="mt-2 text-sm">Povratak sa plaćanja nije uspeo, ali to ne znači da plaćanje nije prošlo.</p>}
            {o.checkoutUrl && (
              <a href={o.checkoutUrl} className={`${buttonVariants({ variant: "neutral" })} mt-4`}>Nastavi plaćanje</a>
            )}
          </Box>
        </>
      )}

      {o.status === "PAID" && (
        <>
          <PageTitle>{extension ? "Parking je produžen" : "Parking je aktivan"}</PageTitle>
          <Box color="bg-success text-white">
            <div className="mb-3 flex items-center gap-2"><ZoneTag name={o.zoneName} color={o.zoneColor} /><span className="font-heading">{o.plate}</span></div>
            <p className="text-3xl font-heading">do {o.sessionEndsAt && formatTime(o.sessionEndsAt)}</p>
            <p className="mt-2 text-sm">
              Plaćeno {money(o.amount, o.currency)} · {o.paidAt && formatDateTime(o.paidAt)} · {o.paymentMethod}
            </p>
            {o.globalTransactionId && <p className="text-sm">Transakcija: {o.globalTransactionId}</p>}
          </Box>
          <Link to="/" className={`${buttonVariants()} mt-6`}>Na početnu</Link>
        </>
      )}

      {o.status === "FAILED" && (
        <>
          <PageTitle>Plaćanje nije uspelo</PageTitle>
          <Box color="bg-danger text-white">
            <p className="font-heading">{failureText(o.failureReason)}</p>
            {extension && <p className="mt-2">Ranije plaćeno vreme parkiranja nije promenjeno.</p>}
            {o.refunded && <p className="mt-2">Novac se vraća istim načinom plaćanja.</p>}
          </Box>
          <Link to={extension ? "/" : `/parkiranje/novo?zona=${o.zoneId}&tablica=${o.plate}&jedinica=${o.units}`}
                className={`${buttonVariants()} mt-6`}>
            {extension ? "Na početnu" : "Pokušaj ponovo"}
          </Link>
        </>
      )}
    </div>
  );
}

function Box({ color, children }: { color: string; children: React.ReactNode }) {
  return <div className={`rounded-base border-2 border-border p-5 shadow-shadow ${color}`}>{children}</div>;
}
