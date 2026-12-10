import type { ReactNode } from "react";
import { NavLink, Outlet } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { useLogout, useMe } from "@/auth";
import { cn } from "@/lib/utils";

const link = ({ isActive }: { isActive: boolean }) =>
  cn("px-3 py-1.5 rounded-base border-2 font-heading", isActive ? "bg-main border-border shadow-shadow" : "border-transparent hover:border-border");

export function Layout() {
  const { data: me } = useMe();
  const logout = useLogout();
  return (
    <div className="min-h-screen">
      <header className="border-b-4 border-border bg-secondary-background">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center gap-2 px-4 py-3">
          <NavLink to="/" className="mr-4 text-2xl font-heading tracking-tight">
            <span className="rounded-base border-2 border-border bg-main px-2 shadow-shadow">P</span> PARKING
          </NavLink>
          {me?.role === "DRIVER" && (
            <nav className="flex flex-wrap gap-1">
              <NavLink to="/" end className={link}>Početna</NavLink>
              <NavLink to="/zone" className={link}>Zone</NavLink>
              <NavLink to="/vozila" className={link}>Vozila</NavLink>
              <NavLink to="/istorija" className={link}>Istorija</NavLink>
              <NavLink to="/lozinka" className={link}>Lozinka</NavLink>
            </nav>
          )}
          {me?.role === "ADMIN" && !me.mustChangePassword && (
            <nav className="flex flex-wrap gap-1">
              <NavLink to="/admin/zone" className={link}>Zone i lokacije</NavLink>
              <NavLink to="/lozinka" className={link}>Lozinka</NavLink>
            </nav>
          )}
          <div className="ml-auto flex items-center gap-3">
            {me && <span className="hidden text-sm sm:inline">{me.fullName}</span>}
            {me && <Button variant="neutral" size="sm" onClick={logout}>Odjava</Button>}
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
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
  const message = error instanceof Error ? error.message : "Došlo je do greške.";
  return (
    <div role="alert" className="rounded-base border-2 border-border bg-danger px-4 py-3 font-heading text-white shadow-shadow">
      {message}
    </div>
  );
}

export function ZoneTag({ name, color }: { name: string; color: string }) {
  return (
    <span className="inline-block rounded-base border-2 border-border px-2 py-0.5 font-heading text-sm uppercase"
          style={{ background: color, color: readableOn(color) }}>
      {name}
    </span>
  );
}

export function readableOn(hex: string): string {
  const n = parseInt(hex.slice(1), 16);
  const r = (n >> 16) & 255, g = (n >> 8) & 255, b = n & 255;
  return 0.299 * r + 0.587 * g + 0.114 * b > 150 ? "#000" : "#fff";
}
