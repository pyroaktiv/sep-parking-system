import { useState, type FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, post } from "@/api/client";
import type { ApiKey, Client, CreatedUser, PaymentMethod } from "@/api/types";
import { ErrorBox, Field, PageTitle, SecretBox } from "@/components/Layout";
import { MerchantCard } from "@/components/MerchantCard";
import { formatDateTime } from "@/lib/format";

/** Detalji klijenta: korisnici, prodavci i njihove pretplate. */
export function AdminClientPage() {
  const { clientId = "" } = useParams();
  const qc = useQueryClient();
  const key = ["clients", clientId];
  const { data: client, error } = useQuery({ queryKey: key, queryFn: () => api<Client>(`/api/admin/clients/${clientId}`) });
  const { data: methods } = useQuery({ queryKey: ["methods"], queryFn: () => api<PaymentMethod[]>("/api/admin/payment-methods") });
  const [createdUser, setCreatedUser] = useState<CreatedUser | null>(null);
  const [createdKey, setCreatedKey] = useState<ApiKey | null>(null);

  const addUser = useMutation({
    mutationFn: (body: Record<string, FormDataEntryValue | null>) => post<CreatedUser>(`/api/admin/clients/${clientId}/users`, body),
    onSuccess: (u) => {
      setCreatedUser(u);
      qc.invalidateQueries({ queryKey: key });
    },
  });
  const addMerchant = useMutation({
    mutationFn: (body: Record<string, FormDataEntryValue | null>) => post<ApiKey>(`/api/admin/clients/${clientId}/merchants`, body),
    onSuccess: (k) => {
      setCreatedKey(k);
      qc.invalidateQueries({ queryKey: key });
    },
  });

  function submitUser(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    addUser.mutate({ fullName: f.get("fullName"), username: f.get("username") });
    e.currentTarget.reset();
  }

  function submitMerchant(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    addMerchant.mutate({
      merchantCode: String(f.get("merchantCode") ?? "").toUpperCase(), name: f.get("merchantName"),
      webhookUrl: f.get("newWebhookUrl"), successUrl: f.get("newSuccessUrl"), failedUrl: f.get("newFailedUrl"),
      errorUrl: f.get("newErrorUrl"),
    });
  }

  if (error) return <ErrorBox error={error} />;
  if (!client) return <p>Učitavanje…</p>;

  return (
    <>
      <PageTitle action={<Link to="/admin/klijenti" className="font-heading underline">← Svi klijenti</Link>}>{client.name}</PageTitle>
      <div className="grid gap-8 lg:grid-cols-[1fr_22rem]">
        <div className="grid content-start gap-6">
          {client.merchants.length === 0 && <p>Klijent još nema prodavaca.</p>}
          {client.merchants.map((m) => (
            <MerchantCard key={m.id} merchant={m} scope="admin" methods={methods} invalidate={key} />
          ))}
        </div>

        <div className="grid content-start gap-6">
          <Card>
            <CardHeader><CardTitle>Korisnici</CardTitle></CardHeader>
            <CardContent className="grid gap-3">
              <ul className="grid gap-1 text-sm">
                {client.users.map((u) => (
                  <li key={u.id}>
                    <b>{u.username}</b> · {u.fullName}
                    <div className="text-xs">
                      {u.mustChangePassword ? "čeka promenu privremene lozinke" : `poslednja prijava: ${formatDateTime(u.lastLoginAt)}`}
                    </div>
                  </li>
                ))}
              </ul>
              {createdUser && (
                <SecretBox title={`Privremena lozinka za ${createdUser.username}`} value={createdUser.temporaryPassword}
                           note="Pri prvoj prijavi korisnik mora da je promeni." onClose={() => setCreatedUser(null)} />
              )}
              <form onSubmit={submitUser} className="grid gap-3">
                <Field id="fullName" label="Ime i prezime" maxLength={100} />
                <Field id="username" label="Korisničko ime" maxLength={254} autoComplete="off" />
                <ErrorBox error={addUser.error} />
                <Button type="submit" size="sm" disabled={addUser.isPending}>Dodaj korisnika</Button>
              </form>
            </CardContent>
          </Card>

          <Card>
            <CardHeader><CardTitle>Nov prodavac</CardTitle></CardHeader>
            <CardContent className="grid gap-3">
              {createdKey && (
                <SecretBox title={`API ključ prodavca ${createdKey.merchantCode}`} value={createdKey.apiKey}
                           note="Upišite ga u tajne prodavca (MERCHANT_PASSWORD / API_KEY). Prikazuje se samo jednom."
                           onClose={() => setCreatedKey(null)} />
              )}
              <form onSubmit={submitMerchant} className="grid gap-3">
                <Field id="merchantCode" label="MERCHANT_ID (npr. SHOP-NS-01)" pattern="[A-Za-z0-9][A-Za-z0-9-]{2,29}" />
                <Field id="merchantName" label="Naziv (prikazuje se na checkout-u)" maxLength={100} />
                <Field id="newWebhookUrl" label="Webhook URL" type="url" pattern="https://.*" />
                <Field id="newSuccessUrl" label="SUCCESS_URL" type="url" pattern="https://.*" />
                <Field id="newFailedUrl" label="FAILED_URL" type="url" pattern="https://.*" />
                <Field id="newErrorUrl" label="ERROR_URL" type="url" pattern="https://.*" />
                <ErrorBox error={addMerchant.error} />
                <Button type="submit" size="sm" disabled={addMerchant.isPending}>Dodaj prodavca</Button>
              </form>
            </CardContent>
          </Card>
        </div>
      </div>
    </>
  );
}
