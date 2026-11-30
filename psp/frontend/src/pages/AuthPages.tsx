import type React from "react";
import { useState, type FormEvent } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { ErrorBox, Field } from "@/components/Layout";
import { post } from "@/api/client";
import type { Me } from "@/api/types";
import { homeFor, useMe } from "@/auth";

function AuthCard({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="mx-auto max-w-md">
      <Card>
        <CardHeader><CardTitle className="text-2xl">{title}</CardTitle></CardHeader>
        <CardContent>{children}</CardContent>
      </Card>
    </div>
  );
}

export function LoginPage() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const from = (useLocation().state as { from?: string } | null)?.from;
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setBusy(true);
    setError(null);
    try {
      const me = await post<Me>("/api/auth/login", { username: form.get("username"), password: form.get("password") });
      qc.setQueryData(["me"], me);
      navigate(me.mustChangePassword ? "/lozinka" : from ?? homeFor(me), { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthCard title="Prijava na PSP portal">
      <form onSubmit={submit} className="grid gap-4">
        <Field id="username" label="Korisničko ime" autoComplete="username" />
        <Field id="password" label="Lozinka" type="password" autoComplete="current-password" />
        <ErrorBox error={error} />
        <Button type="submit" disabled={busy}>Prijavi se</Button>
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
