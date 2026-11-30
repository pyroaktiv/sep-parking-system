import { useQuery } from "@tanstack/react-query";
import { api } from "@/api/client";
import type { Merchant } from "@/api/types";
import { ErrorBox, PageTitle } from "@/components/Layout";
import { MerchantCard } from "@/components/MerchantCard";

/** Klijentski portal: prodavci klijenta, njihove metode plaćanja, ključevi i adrese. */
export function ClientMerchantsPage() {
  const { data: merchants, isLoading, error } = useQuery({
    queryKey: ["merchants"],
    queryFn: () => api<Merchant[]>("/api/client/merchants"),
  });

  return (
    <>
      <PageTitle>Moji prodavci</PageTitle>
      <ErrorBox error={error} />
      {isLoading && <p>Učitavanje…</p>}
      {merchants?.length === 0 && <p>Nemate prodavaca. Prodavce dodaje administrator PSP-a.</p>}
      <div className="grid gap-6">
        {merchants?.map((m) => <MerchantCard key={m.id} merchant={m} scope="client" invalidate={["merchants"]} />)}
      </div>
    </>
  );
}
