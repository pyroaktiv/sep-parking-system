import type { FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { ErrorBox, Field } from "@/components/Layout";

/** Unos šestocifrenog koda iz Authenticator aplikacije. */
export function CodeForm({ busy, submitLabel, error, onSubmit }: {
  busy: boolean;
  submitLabel: string;
  error?: unknown;
  onSubmit: (code: string) => void;
}) {
  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    onSubmit(String(new FormData(e.currentTarget).get("code")));
  }

  return (
    <form onSubmit={submit} className="grid gap-4">
      <Field id="code" label="Kod iz aplikacije (6 cifara)" inputMode="numeric" pattern="\d{6}" maxLength={6}
             autoComplete="one-time-code" autoFocus />
      <ErrorBox error={error} />
      <Button type="submit" disabled={busy}>{submitLabel}</Button>
    </form>
  );
}
