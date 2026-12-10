import type React from "react";
import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { ErrorBox } from "@/components/Layout";
import { post } from "@/api/client";
import { homeFor } from "@/auth";
import type { Me } from "@/api/types";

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

export function Field({ id, label, ...props }: { id: string; label: string } & React.ComponentProps<"input">) {
  return (
    <div className="grid gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      <Input id={id} name={id} required {...props} />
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
      const me = await post<Me>("/api/auth/login", { email: form.get("email"), password: form.get("password") });
      qc.setQueryData(["me"], me);
      navigate(me.mustChangePassword ? "/lozinka" : from ?? homeFor(me), { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthCard title="Prijava">
      <form onSubmit={submit} className="grid gap-4">
        <Field id="email" label="E-pošta" type="email" autoComplete="username" />
        <Field id="password" label="Lozinka" type="password" autoComplete="current-password" />
        <ErrorBox error={error} />
        <Button type="submit" disabled={busy}>Prijavi se</Button>
        <p className="text-sm">Nemaš nalog? <Link to="/registracija" className="font-heading underline">Registruj se</Link></p>
      </form>
    </AuthCard>
  );
}

export function RegisterPage() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setBusy(true);
    setError(null);
    try {
      await post("/api/auth/register", {
        email: form.get("email"), fullName: form.get("fullName"), password: form.get("password"),
      });
      const me = await post<Me>("/api/auth/login", { email: form.get("email"), password: form.get("password") });
      qc.setQueryData(["me"], me);
      navigate("/vozila", { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthCard title="Registracija">
      <form onSubmit={submit} className="grid gap-4">
        <Field id="fullName" label="Ime i prezime" autoComplete="name" maxLength={100} />
        <Field id="email" label="E-pošta" type="email" autoComplete="email" />
        <Field id="password" label="Lozinka (najmanje 12 znakova, slova i cifre)" type="password" minLength={12}
               maxLength={72} autoComplete="new-password" />
        <ErrorBox error={error} />
        <Button type="submit" disabled={busy}>Napravi nalog</Button>
        <p className="text-sm">Već imaš nalog? <Link to="/prijava" className="font-heading underline">Prijavi se</Link></p>
      </form>
    </AuthCard>
  );
}
