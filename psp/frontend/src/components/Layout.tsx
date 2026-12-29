import type React from "react";
import type { ReactNode } from "react";
import { NavLink, Outlet } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { isReady, useLogout, useMe } from "@/auth";
import { cn } from "@/lib/utils";

const link = ({ isActive }: { isActive: boolean }) =>
  cn("px-3 py-1.5 rounded-base border-2 font-heading", isActive ? "bg-main border-border shadow-shadow" : "border-transparent hover:border-border");

function Logo({ suffix }: { suffix: string }) {
  return (
    <span className="mr-4 text-2xl font-heading tracking-tight">
      <span className="rounded-base border-2 border-border bg-main px-2 shadow-shadow">P</span> PSP {suffix}
    </span>
  );
}

export function PortalLayout() {
  const { data: me } = useMe();
  const logout = useLogout();
  const ready = me && isReady(me);
  return (
    <div className="min-h-screen">
      <header className="border-b-4 border-border bg-secondary-background">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-2 px-4 py-3">
          <Logo suffix="PORTAL" />
          {ready && me.role === "ADMIN" && (
            <nav className="flex flex-wrap gap-1">
              <NavLink to="/admin/klijenti" className={link}>Klijenti</NavLink>
              <NavLink to="/admin/nalozi" className={link}>Nalozi</NavLink>
              <NavLink to="/admin/metode" className={link}>Načini plaćanja</NavLink>
              <NavLink to="/admin/transakcije" className={link}>Transakcije</NavLink>
              <NavLink to="/admin/audit" className={link}>Audit log</NavLink>
              <NavLink to="/lozinka" className={link}>Lozinka</NavLink>
            </nav>
          )}
          {ready && me.role === "CLIENT" && (
            <nav className="flex flex-wrap gap-1">
              <NavLink to="/portal" end className={link}>Prodavci</NavLink>
              <NavLink to="/portal/transakcije" className={link}>Transakcije</NavLink>
              <NavLink to="/lozinka" className={link}>Lozinka</NavLink>
            </nav>
          )}
          <div className="ml-auto flex items-center gap-3">
            {me && <span className="hidden text-sm sm:inline">{me.fullName}{me.clientName ? ` · ${me.clientName}` : ""}</span>}
            {me && <Button variant="neutral" size="sm" onClick={logout}>Odjava</Button>}
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  );
}

export function CheckoutLayout() {
  return (
    <div className="min-h-screen">
      <header className="border-b-4 border-border bg-secondary-background">
        <div className="mx-auto flex max-w-2xl items-center px-4 py-3">
          <Logo suffix="CHECKOUT" />
          <span className="ml-auto text-sm">Bezbedno plaćanje</span>
        </div>
      </header>
      <main className="mx-auto max-w-2xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  );
}

export function PageTitle({ children, action }: { children: ReactNode; action?: ReactNode }) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
      <h1 className="text-3xl sm:text-4xl">{children}</h1>
      {action}
    </div>
  );
}

export function ErrorBox({ error }: { error: unknown }) {
  if (!error) return null;
  const message = error instanceof Error ? error.message : typeof error === "string" ? error : "Došlo je do greške.";
  return (
    <div role="alert" className="rounded-base border-2 border-border bg-danger px-4 py-3 font-heading text-white shadow-shadow">
      {message}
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

/** Tajna (lozinka ili API ključ) koja se prikazuje samo jednom. */
export function SecretBox({ title, value, note, onClose }: { title: string; value: string; note: string; onClose: () => void }) {
  return (
    <div className="grid gap-2 rounded-base border-2 border-border bg-warning p-4 shadow-shadow">
      <span className="font-heading">{title}</span>
      <code className="break-all rounded-base border-2 border-border bg-secondary-background px-3 py-2 font-mono text-sm">{value}</code>
      <span className="text-sm">{note}</span>
      <div className="flex gap-2">
        <Button size="sm" variant="neutral" onClick={() => navigator.clipboard?.writeText(value)}>Kopiraj</Button>
        <Button size="sm" variant="neutral" onClick={onClose}>Sačuvao sam, zatvori</Button>
      </div>
    </div>
  );
}

export const selectClass =
  "h-10 w-full rounded-base border-2 border-border bg-secondary-background px-3 font-base focus-visible:outline-hidden focus-visible:ring-2 focus-visible:ring-black";
