import { useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { QRCodeSVG } from "qrcode.react";
import { CodeForm } from "@/components/CodeForm";
import { ErrorBox } from "@/components/Layout";
import { AuthCard } from "@/pages/AuthPages";
import { post } from "@/api/client";
import type { Me, MfaSetup } from "@/api/types";
import { homeFor } from "@/auth";

/** Podešavanje MFA pri prvoj prijavi (PCI DSS 8.4). Tajna se prikazuje samo ovde, dok je korisnik ne potvrdi kodom. */
export function MfaSetupPage() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const { data: setup, error } = useQuery({
    queryKey: ["mfa-setup"],
    queryFn: () => post<MfaSetup>("/api/auth/mfa/setup"),
    staleTime: Infinity,
    gcTime: 0,
    retry: false,
  });
  const confirm = useMutation({
    mutationFn: (code: string) => post<Me>("/api/auth/mfa/confirm", { code }),
    onSuccess: (me) => {
      qc.setQueryData(["me"], me);
      navigate(homeFor(me), { replace: true });
    },
  });

  return (
    <AuthCard title="Dvofaktorska prijava">
      <ErrorBox error={error} />
      {setup && (
        <div className="grid gap-4">
          <p className="text-sm">Skenirajte QR kod aplikacijom Google ili Microsoft Authenticator, pa unesite kod koji prikaže.</p>
          <div className="mx-auto rounded-base border-2 border-border bg-white p-3 shadow-shadow">
            <QRCodeSVG value={setup.otpAuthUri} size={200} />
          </div>
          <div className="text-sm">
            Ako kod ne može da se skenira, unesite ključ ručno:
            <code className="mt-1 block break-all font-mono">{setup.secret}</code>
          </div>
          <CodeForm busy={confirm.isPending} submitLabel="Potvrdi" error={confirm.error} onSubmit={confirm.mutate} />
        </div>
      )}
    </AuthCard>
  );
}
