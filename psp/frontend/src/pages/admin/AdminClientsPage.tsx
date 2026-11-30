import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api, post } from "@/api/client";
import type { Client, CreatedUser } from "@/api/types";
import { ErrorBox, Field, PageTitle, SecretBox } from "@/components/Layout";

/** Registracija novih klijenata obavlja administrator; prvi korisnik dobija privremenu lozinku. */
export function AdminClientsPage() {
  const qc = useQueryClient();
  const { data: clients, isLoading } = useQuery({ queryKey: ["clients"], queryFn: () => api<Client[]>("/api/admin/clients") });
  const [created, setCreated] = useState<CreatedUser | null>(null);

  const create = useMutation({
    mutationFn: (body: Record<string, FormDataEntryValue | null>) => post<CreatedUser>("/api/admin/clients", body),
    onSuccess: (user) => {
      setCreated(user);
      qc.invalidateQueries({ queryKey: ["clients"] });
    },
  });

  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    create.mutate({ name: f.get("name"), userFullName: f.get("userFullName"), username: f.get("username") });
    e.currentTarget.reset();
  }

  return (
    <>
      <PageTitle>Klijenti</PageTitle>
      <div className="grid gap-8 lg:grid-cols-[1fr_22rem]">
        <div>
          {isLoading && <p>Učitavanje…</p>}
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Klijent</TableHead>
                <TableHead>Prodavci</TableHead>
                <TableHead>Korisnici</TableHead>
                <TableHead />
              </TableRow>
            </TableHeader>
            <TableBody>
              {clients?.map((c) => (
                <TableRow key={c.id}>
                  <TableCell className="font-heading">{c.name}</TableCell>
                  <TableCell className="font-mono text-xs">{c.merchants.map((m) => m.merchantCode).join(", ") || "–"}</TableCell>
                  <TableCell className="text-xs">{c.users.map((u) => u.username).join(", ") || "–"}</TableCell>
                  <TableCell><Link to={`/admin/klijenti/${c.id}`} className="font-heading underline">Detalji</Link></TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          {clients?.length === 0 && <p className="mt-4">Još nema klijenata.</p>}
        </div>

        <Card>
          <CardHeader><CardTitle>Nov klijent</CardTitle></CardHeader>
          <CardContent className="grid gap-4">
            {created && (
              <SecretBox title={`Privremena lozinka za ${created.username}`} value={created.temporaryPassword}
                         note="Predajte je korisniku; pri prvoj prijavi mora je promeniti."
                         onClose={() => setCreated(null)} />
            )}
            <form onSubmit={submit} className="grid gap-3">
              <Field id="name" label="Naziv klijenta" maxLength={100} />
              <Field id="userFullName" label="Ime i prezime prvog korisnika" maxLength={100} />
              <Field id="username" label="Korisničko ime (npr. e-pošta)" maxLength={254} autoComplete="off" />
              <ErrorBox error={create.error} />
              <Button type="submit" disabled={create.isPending}>Registruj klijenta</Button>
            </form>
          </CardContent>
        </Card>
      </div>
    </>
  );
}
