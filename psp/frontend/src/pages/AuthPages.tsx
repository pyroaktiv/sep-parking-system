import type React from "react";
import { useState, type FormEvent } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { CodeForm } from "@/components/CodeForm";
import { ErrorBox, Field } from "@/components/Layout";
import { post } from "@/api/client";
import type { Me } from "@/api/types";
import { homeFor, isReady, useMe } from "@/auth";

export function AuthCard({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="mx-auto max-w-md">
      <Card>
        <CardHeader><CardTitle className="text-2xl">{title}</CardTitle></CardHeader>
        <CardContent>{children}</CardContent>
      </Card>
    </div>
  );
}

/**
 * Lozinka i kod se šalju zajedno, tek sa drugog ekrana. On se zato prikazuje i kada je lozinka
 * pogrešna, a odgovor servera ne otkriva koji faktor nije prošao (PCI DSS 8.5.1).
 */
export function LoginPage() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const from = (useLocation().state as { from?: string } | null)?.from;
  const [credentials, setCredentials] = useState<{ username: string; password: string } | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  function submitPassword(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setError(null);
    setCredentials({ username: String(form.get("username")), password: String(form.get("password")) });
  }

  async function login(code: string | null) {
    setBusy(true);
    try {
      const me = await post<Me>("/api/auth/login", { ...credentials, code });
      qc.setQueryData(["me"], me);
      navigate(isReady(me) ? from ?? homeFor(me) : homeFor(me), { replace: true });
    } catch (err) {
      setError(err);
      setCredentials(null);
    } finally {
      setBusy(false);
    }
  }

  if (credentials) {
    return (
      <AuthCard title="Kod iz aplikacije">
        <CodeForm busy={busy} submitLabel="Prijavi se" onSubmit={login} />
        <div className="mt-4 flex flex-wrap gap-2">
          <Button variant="neutral" size="sm" disabled={busy} onClick={() => login(null)}>Prva prijava, još nemam kod</Button>
          <Button variant="neutral" size="sm" disabled={busy} onClick={() => setCredentials(null)}>Nazad</Button>
        </div>
      </AuthCard>
    );
  }
  return (
    <AuthCard title="Prijava na PSP portal">
      <form onSubmit={submitPassword} className="grid gap-4">
        <Field id="username" label="Korisničko ime" autoComplete="username" />
        <Field id="password" label="Lozinka" type="password" autoComplete="current-password" />
        <ErrorBox error={error} />
        <Button type="submit">Nastavi</Button>
        <p className="text-sm">Naloge klijenata otvara administrator PSP-a.</p>
      </form>
    </AuthCard>
  );
}

export function ChangePasswordPage() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const { data: me } = useMe();
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    if (form.get("newPassword") !== form.get("repeatPassword")) {
      setError(new Error("Nove lozinke se ne poklapaju."));
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const updated = await post<Me>("/api/auth/password", {
        currentPassword: form.get("currentPassword"), newPassword: form.get("newPassword"),
      });
      qc.setQueryData(["me"], updated);
      navigate(homeFor(updated), { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthCard title="Promena lozinke">
      {me?.mustChangePassword && (
        <p className="mb-4 text-sm">Pre nastavka rada morate promeniti početnu, odnosno privremenu lozinku.</p>
      )}
      <form onSubmit={submit} className="grid gap-4">
        <Field id="currentPassword" label="Trenutna lozinka" type="password" autoComplete="current-password" />
        <Field id="newPassword" label="Nova lozinka (najmanje 12 znakova, slova i cifre)" type="password"
               minLength={12} maxLength={72} autoComplete="new-password" />
        <Field id="repeatPassword" label="Ponovljena nova lozinka" type="password" minLength={12} maxLength={72}
               autoComplete="new-password" />
        <ErrorBox error={error} />
        <Button type="submit" disabled={busy}>Promeni lozinku</Button>
      </form>
    </AuthCard>
  );
}
