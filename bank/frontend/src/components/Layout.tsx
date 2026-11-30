import type { ReactNode } from "react";

export function Layout({ children }: { children: ReactNode }) {
  return (
    <div className="min-h-screen">
      <header className="border-b-4 border-border bg-secondary-background">
        <div className="mx-auto flex max-w-5xl items-center gap-2 px-4 py-3">
          <span className="text-2xl font-heading tracking-tight">
            <span className="rounded-base border-2 border-border bg-main px-2 shadow-shadow">B</span> BANKA
          </span>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">{children}</main>
    </div>
  );
}

export function ErrorBox({ message }: { message: string | null }) {
  if (!message) return null;
  return (
    <div role="alert" className="rounded-base border-2 border-border bg-danger px-4 py-3 font-heading text-white shadow-shadow">
      {message}
    </div>
  );
}
