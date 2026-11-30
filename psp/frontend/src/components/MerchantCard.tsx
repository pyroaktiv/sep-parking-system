import { useState, type FormEvent } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { ErrorBox, Field, SecretBox, selectClass } from "@/components/Layout";
import { api, post } from "@/api/client";
import type { ApiKey, Merchant, PaymentMethod, Subscription } from "@/api/types";
import { formatDateTime } from "@/lib/format";

type Scope = "admin" | "client";

/**
 * Jedan prodavac: adrese, API ključ (prikaz jednom i rotacija) i pretplate na načine plaćanja.
 * Podešavanja pretplate (npr. MERCHANT_ID kod banke) menja samo administrator; klijent ih vidi i
 * uključuje ili isključuje metodu, uz pravilo da uvek ostaje bar jedna aktivna.
 */
export function MerchantCard({ merchant, scope, methods, invalidate }: {
  merchant: Merchant;
  scope: Scope;
  methods?: PaymentMethod[];
  invalidate: string[];
}) {
  const qc = useQueryClient();
  const base = scope === "admin" ? "/api/admin" : "/api/client";
  const refresh = () => qc.invalidateQueries({ queryKey: invalidate });
  const [apiKey, setApiKey] = useState<ApiKey | null>(null);
  const [editingUrls, setEditingUrls] = useState(false);

  const rotate = useMutation({
    mutationFn: () => post<ApiKey>(`${base}/merchants/${merchant.id}/api-key`),
    onSuccess: (key) => {
      setApiKey(key);
      refresh();
    },
  });
  const toggle = useMutation({
    mutationFn: (s: Subscription) =>
      api(`${base}/merchants/${merchant.id}/subscriptions/${s.methodCode}/active`, {
        method: "PUT", body: JSON.stringify({ active: !s.active }),
      }),
    onSuccess: refresh,
  });
  const saveUrls = useMutation({
    mutationFn: (body: Record<string, FormDataEntryValue | null>) =>
      api(`${base}/merchants/${merchant.id}/urls`, { method: "PUT", body: JSON.stringify(body) }),
    onSuccess: () => {
      setEditingUrls(false);
      refresh();
    },
  });

  function submitUrls(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    saveUrls.mutate({
      webhookUrl: f.get("webhookUrl"), successUrl: f.get("successUrl"), failedUrl: f.get("failedUrl"), errorUrl: f.get("errorUrl"),
    });
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex flex-wrap items-center gap-3 text-xl">
          {merchant.name}
          <code className="rounded-base border-2 border-border bg-main px-2 py-0.5 font-mono text-sm">{merchant.merchantCode}</code>
        </CardTitle>
      </CardHeader>
      <CardContent className="grid gap-6">
        {/* ---------------------------------------------------------- API ključ */}
        <section className="grid gap-2">
          <h3 className="font-heading">API ključ (MERCHANT_PASSWORD / API_KEY)</h3>
          <p className="text-sm">
            Ključ se prikazuje samo jednom. Posle rotacije stari ključ važi još 24 sata.
            {merchant.previousKeyValidUntil && <> Prethodni ključ važi do <b>{formatDateTime(merchant.previousKeyValidUntil)}</b>.</>}
          </p>
          {apiKey ? (
            <SecretBox title={`Novi API ključ za ${apiKey.merchantCode}`} value={apiKey.apiKey}
                       note="Upišite ga u tajne prodavca. Posle zatvaranja više se ne može pročitati."
                       onClose={() => setApiKey(null)} />
          ) : (
            <div>
              <Button size="sm" variant="neutral" disabled={rotate.isPending}
                      onClick={() => confirm("Generisati nov API ključ?") && rotate.mutate()}>
                Generiši nov ključ
              </Button>
            </div>
          )}
          <ErrorBox error={rotate.error} />
        </section>

        {/* ---------------------------------------------------------- adrese */}
        <section className="grid gap-2">
          <div className="flex items-center gap-3">
            <h3 className="font-heading">Adrese prodavca</h3>
            {!editingUrls && <Button size="xs" variant="neutral" onClick={() => setEditingUrls(true)}>Izmeni</Button>}
          </div>
          {editingUrls ? (
            <form onSubmit={submitUrls} className="grid gap-3">
              <Field id="webhookUrl" label="Webhook URL" type="url" pattern="https://.*" defaultValue={merchant.webhookUrl} />
              <Field id="successUrl" label="SUCCESS_URL" type="url" pattern="https://.*" defaultValue={merchant.successUrl} />
              <Field id="failedUrl" label="FAILED_URL" type="url" pattern="https://.*" defaultValue={merchant.failedUrl} />
              <Field id="errorUrl" label="ERROR_URL" type="url" pattern="https://.*" defaultValue={merchant.errorUrl} />
              <ErrorBox error={saveUrls.error} />
              <div className="flex gap-2">
                <Button type="submit" size="sm" disabled={saveUrls.isPending}>Sačuvaj</Button>
                <Button type="button" size="sm" variant="neutral" onClick={() => setEditingUrls(false)}>Otkaži</Button>
              </div>
            </form>
          ) : (
            <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
              <dt>Webhook</dt><dd className="break-all font-mono">{merchant.webhookUrl}</dd>
              <dt>SUCCESS_URL</dt><dd className="break-all font-mono">{merchant.successUrl}</dd>
              <dt>FAILED_URL</dt><dd className="break-all font-mono">{merchant.failedUrl}</dd>
              <dt>ERROR_URL</dt><dd className="break-all font-mono">{merchant.errorUrl}</dd>
            </dl>
          )}
        </section>

        {/* ---------------------------------------------------------- pretplate */}
        <section className="grid gap-3">
          <h3 className="font-heading">Načini plaćanja</h3>
          {merchant.subscriptions.length === 0 && <p className="text-sm">Prodavac još nema pretplata.</p>}
          {merchant.subscriptions.map((s) => (
            <div key={s.methodCode} className="flex flex-wrap items-center gap-3 rounded-base border-2 border-border p-3">
              <span className="font-heading">{s.methodName}</span>
              <Badge className={s.active ? "bg-success text-white" : ""}>{s.active ? "aktivna" : "isključena"}</Badge>
              {!s.methodActive && <Badge className="bg-warning">plug-in isključen</Badge>}
              <span className="text-sm">
                {s.settingsSchema.map((st) => `${st.label}: ${s.settings[st.key] ?? "–"}`).join(" · ")}
              </span>
              <Button size="sm" variant="neutral" className="ml-auto" disabled={toggle.isPending} onClick={() => toggle.mutate(s)}>
                {s.active ? "Isključi" : "Uključi"}
              </Button>
            </div>
          ))}
          <ErrorBox error={toggle.error} />
          {scope === "admin" && methods && <SubscriptionForm merchant={merchant} methods={methods} onSaved={refresh} />}
        </section>
      </CardContent>
    </Card>
  );
}

/** Administrator unosi podešavanja pretplate po listi settings iz deskriptora plug-ina. */
function SubscriptionForm({ merchant, methods, onSaved }: { merchant: Merchant; methods: PaymentMethod[]; onSaved: () => void }) {
  const [code, setCode] = useState(methods[0]?.code ?? "");
  const method = methods.find((m) => m.code === code);
  const current = merchant.subscriptions.find((s) => s.methodCode === code);
  const save = useMutation({
    mutationFn: (settings: Record<string, string>) =>
      api(`/api/admin/merchants/${merchant.id}/subscriptions/${code}`, { method: "PUT", body: JSON.stringify({ settings }) }),
    onSuccess: onSaved,
  });

  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    const settings: Record<string, string> = {};
    method?.settingsSchema.forEach((s) => (settings[s.key] = String(f.get(s.key) ?? "")));
    save.mutate(settings);
  }

  if (!method) return null;
  return (
    <form key={code} onSubmit={submit} className="grid gap-3 rounded-base border-2 border-dashed border-border p-3">
      <span className="font-heading">Podešavanje pretplate (administrator)</span>
      <div className="grid gap-1.5">
        <Label htmlFor={`method-${merchant.id}`}>Način plaćanja</Label>
        <select id={`method-${merchant.id}`} className={selectClass} value={code} onChange={(e) => setCode(e.target.value)}>
          {methods.map((m) => <option key={m.code} value={m.code}>{m.name} ({m.code})</option>)}
        </select>
      </div>
      {method.settingsSchema.map((s) => (
        <div key={s.key} className="grid gap-1.5">
          <Label htmlFor={`${merchant.id}-${s.key}`}>{s.label}{s.required ? " *" : ""}</Label>
          <Input id={`${merchant.id}-${s.key}`} name={s.key} required={s.required} defaultValue={current?.settings[s.key] ?? ""} />
        </div>
      ))}
      <ErrorBox error={save.error} />
      <div>
        <Button type="submit" size="sm" disabled={save.isPending}>{current ? "Sačuvaj podešavanja" : "Dodaj pretplatu"}</Button>
      </div>
    </form>
  );
}
