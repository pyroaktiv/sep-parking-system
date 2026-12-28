import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api } from "@/api/client";
import type { Account } from "@/api/types";
import { useMe } from "@/auth";
import { ErrorBox, PageTitle } from "@/components/Layout";
import { formatDateTime } from "@/lib/format";

const roleLabel = { ADMIN: "administrator", CLIENT: "korisnik klijenta" } as const;

/** Svi nalozi sa ulogom i poslednjom prijavom (PCI DSS 7.2.4); deaktivacija odmah odjavljuje korisnika (8.2.5). */
export function AdminAccountsPage() {
  const qc = useQueryClient();
  const { data: me } = useMe();
  const { data: accounts, isLoading, error } = useQuery({
    queryKey: ["accounts"], queryFn: () => api<Account[]>("/api/admin/users"),
  });
  const toggle = useMutation({
    mutationFn: (a: Account) =>
      api<Account>(`/api/admin/users/${a.id}/active`, { method: "PUT", body: JSON.stringify({ active: !a.active }) }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["accounts"] }),
  });

  return (
    <>
      <PageTitle>Nalozi</PageTitle>
      <div className="grid gap-4">
        <ErrorBox error={error ?? toggle.error} />
        {isLoading && <p>Učitavanje…</p>}
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>Korisničko ime</TableHead>
              <TableHead>Ime i prezime</TableHead>
              <TableHead>Uloga</TableHead>
              <TableHead>Klijent</TableHead>
              <TableHead>MFA</TableHead>
              <TableHead>Poslednja prijava</TableHead>
              <TableHead>Status</TableHead>
              <TableHead />
            </TableRow>
          </TableHeader>
          <TableBody>
            {accounts?.map((a) => (
              <TableRow key={a.id}>
                <TableCell className="font-heading">{a.username}</TableCell>
                <TableCell>{a.fullName}</TableCell>
                <TableCell>{roleLabel[a.role]}</TableCell>
                <TableCell>{a.clientName ?? "–"}</TableCell>
                <TableCell>{a.mfaEnabled ? "podešen" : "nije podešen"}</TableCell>
                <TableCell className="whitespace-nowrap">{formatDateTime(a.lastLoginAt)}</TableCell>
                <TableCell>
                  <Badge className={a.active ? "bg-success text-white" : ""}>{a.active ? "aktivan" : "deaktiviran"}</Badge>
                  {a.lockedUntil && new Date(a.lockedUntil) > new Date() && (
                    <div className="mt-1 text-xs">zaključan do {formatDateTime(a.lockedUntil)}</div>
                  )}
                </TableCell>
                <TableCell>
                  {a.id !== me?.id && (
                    <Button size="sm" variant="neutral" disabled={toggle.isPending} onClick={() => toggle.mutate(a)}>
                      {a.active ? "Deaktiviraj" : "Aktiviraj"}
                    </Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
    </>
  );
}
