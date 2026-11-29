import { useEffect, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { api, ApiError, post } from "@/api/client";
import type { Quote } from "@/api/types";
import { ErrorBox, PageTitle } from "@/components/Layout";
import { duration, money } from "@/lib/format";
import { cn } from "@/lib/utils";
import { useZones } from "./ZonesPage";
import { useVehicles } from "./VehiclesPage";

const selectClass =
  "h-10 w-full rounded-base border-2 border-border bg-secondary-background px-3 font-base focus-visible:outline-hidden focus-visible:ring-2 focus-visible:ring-black";

export function NewParkingPage() {
  const qc = useQueryClient();
  const [params] = useSearchParams();
  const { data: zones } = useZones();
  const { data: vehicles } = useVehicles();

  const [zoneId, setZoneId] = useState(params.get("zona") ?? "");
  const [vehicleId, setVehicleId] = useState(params.get("vozilo") ?? "");
  const [units, setUnits] = useState(Number(params.get("jedinica") ?? 1));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  useEffect(() => {
    if (!zoneId && zones?.length) setZoneId(zones[0].id);
  }, [zones, zoneId]);
  useEffect(() => {
    if (!vehicleId && vehicles?.length) setVehicleId(vehicles[0].id);
  }, [vehicles, vehicleId]);

  const zone = zones?.find((z) => z.id === zoneId);
  useEffect(() => {
    if (zone && units > zone.maxRegularUnits) setUnits(zone.maxRegularUnits);
  }, [zone, units]);

  const quote = useQuery({
    queryKey: ["quote", zoneId, units],
    queryFn: () => api<Quote>(`/api/zones/${zoneId}/quote?units=${units}`),
    enabled: !!zone && units >= 1 && units <= zone.maxRegularUnits,
  });

  async function pay() {
    if (!quote.data) return;
    setBusy(true);
    setError(null);
    try {
      const res = await post<{ orderId: string; checkoutUrl: string }>("/api/orders", {
        vehicleId, zoneId, units, displayedAmount: quote.data.amount, currency: quote.data.currency,
      });
      window.location.assign(res.checkoutUrl);
    } catch (e) {
      const err = e instanceof ApiError ? e : new ApiError(0, "NETWORK", "Server nije dostupan.");
      if (err.code === "PRICE_CHANGED") qc.invalidateQueries({ queryKey: ["quote"] });
      setError(err);
      setBusy(false);
    }
  }

  if (vehicles && vehicles.length === 0) {
    return (
      <>
        <PageTitle>Novo parkiranje</PageTitle>
        <p className="mb-4">Prvo dodajte vozilo.</p>
        <Link to="/vozila" className="font-heading underline">Vozila →</Link>
      </>
    );
  }

  const billingClosed = quote.data && !quote.data.billingOpen;

  return (
    <>
      <PageTitle>Novo parkiranje</PageTitle>
      <div className="grid max-w-xl gap-5">
        <div className="grid gap-1.5">
          <Label htmlFor="zona">Zona</Label>
          <select id="zona" className={selectClass} value={zoneId} onChange={(e) => setZoneId(e.target.value)}>
            {zones?.map((z) => <option key={z.id} value={z.id}>{z.name}</option>)}
          </select>
          {zone && (
            <p className="text-sm">
              jedinica {duration(zone.regularUnitMinutes)} · {money(zone.regularUnitPrice, zone.currency)} · najviše {zone.maxRegularUnits}
              {" "}· naplata {zone.billingStart.slice(0, 5)}–{zone.billingEnd.slice(0, 5)}
            </p>
          )}
        </div>

        <div className="grid gap-1.5">
          <Label htmlFor="vozilo">Vozilo</Label>
          <select id="vozilo" className={cn(selectClass, "font-mono")} value={vehicleId} onChange={(e) => setVehicleId(e.target.value)}>
            {vehicles?.map((v) => <option key={v.id} value={v.id}>{v.plate}</option>)}
          </select>
        </div>

        <div className="grid gap-1.5">
          <Label>Broj jedinica</Label>
          <div className="flex flex-wrap gap-2">
            {zone && Array.from({ length: zone.maxRegularUnits }, (_, i) => i + 1).map((n) => (
              <button key={n} type="button" onClick={() => setUnits(n)}
                      className={cn("size-12 rounded-base border-2 border-border font-heading text-lg",
                        n === units ? "bg-main shadow-shadow" : "bg-secondary-background")}>
                {n}
              </button>
            ))}
          </div>
        </div>

        <div className="rounded-base border-2 border-border bg-secondary-background p-5 shadow-shadow">
          <p className="text-sm uppercase">Za plaćanje</p>
          <p className="text-4xl font-heading">{quote.data ? money(quote.data.amount, quote.data.currency) : "…"}</p>
          {quote.data && <p className="mt-1 text-sm">{duration(quote.data.minutes)} od trenutka uplate</p>}
        </div>

        {billingClosed && (
          <p className="rounded-base border-2 border-border bg-warning px-3 py-2 font-heading">
            Van radnog vremena naplate plaćanje nije moguće.
          </p>
        )}
        <PayError error={error} />

        <Button size="lg" onClick={pay} disabled={busy || !quote.data || billingClosed || !vehicleId}>
          {busy ? "Preusmeravanje…" : "PLATI"}
        </Button>
      </div>
    </>
  );
}

function PayError({ error }: { error: ApiError | null }) {
  if (!error) return null;
  if (error.code === "ORDER_IN_PROGRESS") {
    return (
      <div className="rounded-base border-2 border-border bg-warning px-4 py-3 shadow-shadow">
        <p className="font-heading">{error.message}</p>
        <Link to="/" className="font-heading underline">Nastavi započeto plaćanje →</Link>
      </div>
    );
  }
  if (error.code === "PRICE_CHANGED") {
    return <ErrorBox error={new Error(`${error.message} Nova cena je prikazana iznad.`)} />;
  }
  return <ErrorBox error={error} />;
}
