import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api } from "@/api/client";
import type { Zone } from "@/api/types";
import { PageTitle, readableOn } from "@/components/Layout";
import { duration, money } from "@/lib/format";

export function useZones() {
  return useQuery({ queryKey: ["zones"], queryFn: () => api<Zone[]>("/api/zones") });
}

export function ZonesPage() {
  const { data: zones, isLoading } = useZones();
  return (
    <>
      <PageTitle>Zone i lokacije</PageTitle>
      {isLoading && <p>Učitavanje…</p>}
      <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
        {zones?.map((z) => (
          <Link key={z.id} to={`/parkiranje/novo?zona=${z.id}`}
                className="block rounded-base border-2 border-border bg-secondary-background shadow-shadow transition-all hover:translate-x-boxShadowX hover:translate-y-boxShadowY hover:shadow-none">
            <div className="border-b-2 border-border px-4 py-3" style={{ background: z.color, color: readableOn(z.color) }}>
              <p className="text-2xl font-heading uppercase">{z.name}</p>
              {z.address && <p className="text-sm">{z.address}</p>}
            </div>
            <dl className="grid grid-cols-2 gap-x-3 gap-y-1 p-4 text-sm">
              <dt>Jedinica</dt>
              <dd className="font-heading">{duration(z.regularUnitMinutes)} · {money(z.regularUnitPrice, z.currency)}</dd>
              <dt>Najduže</dt>
              <dd className="font-heading">{duration(z.maxRegularUnits * z.regularUnitMinutes)}</dd>
              <dt>Produženje</dt>
              <dd className="font-heading">
                {z.maxExtendedUnits === 0 ? "nije dozvoljeno"
                  : `${duration(z.extendedUnitMinutes)} · ${money(z.extendedUnitPrice, z.currency)}, najviše ${z.maxExtendedUnits}`}
              </dd>
              <dt>Naplata</dt>
              <dd className="font-heading">
                {z.billingStart.slice(0, 5)}–{z.billingEnd.slice(0, 5)} {z.billingOpen ? "" : "(sada se ne naplaćuje)"}
              </dd>
            </dl>
          </Link>
        ))}
      </div>
    </>
  );
}
