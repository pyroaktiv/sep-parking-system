import { useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api, post } from "@/api/client";
import type { PaymentMethod } from "@/api/types";
import { ErrorBox, Field, PageTitle } from "@/components/Layout";

/**
 * Registar plug-inova (O9): novi način plaćanja se dodaje bez gašenja PSP-a. Administrator unese šifru,
 * adresu i ključ plug-ina, a psp-core pročita njegov deskriptor.
 */
export function AdminMethodsPage() {
  const qc = useQueryClient();
  const { data: methods, isLoading } = useQuery({ queryKey: ["methods"], queryFn: () => api<PaymentMethod[]>("/api/admin/payment-methods") });
  const refresh = () => qc.invalidateQueries({ queryKey: ["methods"] });
  const [registered, setRegistered] = useState<PaymentMethod | null>(null);

  const register = useMutation({
    mutationFn: (body: Record<string, FormDataEntryValue | null>) => post<PaymentMethod>("/api/admin/payment-methods", body),
    onMutate: () => setRegistered(null),
    onSuccess: (method) => {
      setRegistered(method);
      refresh();
    },
  });
  const toggle = useMutation({
    mutationFn: (m: PaymentMethod) =>
      api(`/api/admin/payment-methods/${m.code}/active`, { method: "PUT", body: JSON.stringify({ active: !m.active }) }),
    onSuccess: refresh,
  });

  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = e.currentTarget;
    const f = new FormData(form);
    register.mutate(
      { code: String(f.get("code") ?? "").toUpperCase(), baseUrl: f.get("baseUrl"), pluginKey: f.get("pluginKey") },
      { onSuccess: () => form.reset() },
    );
  }

  return (
    <>
      <PageTitle>Načini plaćanja (plug-inovi)</PageTitle>
      <div className="grid gap-8 lg:grid-cols-[1fr_22rem]">
        <div>
          {isLoading && <p>Učitavanje…</p>}
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Šifra</TableHead>
                <TableHead>Naziv</TableHead>
                <TableHead>Adresa plug-ina</TableHead>
                <TableHead>Podešavanja</TableHead>
                <TableHead>Status</TableHead>
                <TableHead />
              </TableRow>
            </TableHeader>
            <TableBody>
              {methods?.map((m) => (
                <TableRow key={m.code}>
                  <TableCell className="font-mono">{m.code}</TableCell>
                  <TableCell className="font-heading">{m.name}</TableCell>
                  <TableCell className="break-all font-mono text-xs">{m.baseUrl}</TableCell>
                  <TableCell className="text-xs">{m.settingsSchema.map((s) => s.label).join(", ") || "–"}</TableCell>
                  <TableCell><Badge className={m.active ? "bg-success text-white" : ""}>{m.active ? "aktivan" : "isključen"}</Badge></TableCell>
                  <TableCell>
                    <Button size="sm" variant="neutral" disabled={toggle.isPending} onClick={() => toggle.mutate(m)}>
                      {m.active ? "Isključi" : "Uključi"}
                    </Button>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <ErrorBox error={toggle.error} />
          <p className="mt-4 text-sm">Isključen plug-in se ne prikazuje na checkout-u, ali plaćanja koja su već u toku se završavaju.</p>
        </div>

        <Card>
          <CardHeader><CardTitle>Registracija plug-ina</CardTitle></CardHeader>
          <CardContent>
            <form onSubmit={submit} className="grid gap-3">
              <Field id="code" label="Šifra (npr. PAYPAL)" pattern="[A-Za-z0-9_]{2,20}" />
              <Field id="baseUrl" label="Adresa plug-ina" type="url" pattern="https://.*" placeholder="https://paypal-plugin:8453/paypal" />
              <Field id="pluginKey" label="HMAC ključ plug-ina (base64)" type="password" autoComplete="off" />
              <ErrorBox error={register.error} />
              {registered && (
                <div role="status" className="rounded-base border-2 border-border bg-success px-4 py-3 font-heading text-white shadow-shadow">
                  Plug-in {registered.code} ({registered.name}) je registrovan: deskriptor je pročitan, bez restarta PSP-a.
                </div>
              )}
              <Button type="submit" disabled={register.isPending}>{register.isPending ? "Čitam deskriptor…" : "Registruj"}</Button>
              <p className="text-xs">Ponovna registracija postojeće šifre menja adresu i ključ i ponovo čita deskriptor.</p>
            </form>
          </CardContent>
        </Card>
      </div>
    </>
  );
}
