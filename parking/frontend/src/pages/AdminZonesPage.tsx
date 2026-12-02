import { useState, type FormEvent, type ReactNode } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api } from "@/api/client";
import type { Zone } from "@/api/types";
import { ErrorBox, PageTitle, ZoneTag } from "@/components/Layout";
import { duration, money } from "@/lib/format";
import { useZones } from "./ZonesPage";

type ZoneForm = {
  code: string;
  name: string;
  type: Zone["type"];
  address: string;
  color: string;
  regularUnitMinutes: string;
  regularUnitPrice: string;
  maxRegularUnits: string;
  extendedUnitMinutes: string;
  extendedUnitPrice: string;
  maxExtendedUnits: string;
  billingStart: string;
  billingEnd: string;
};

const empty: ZoneForm = {
  code: "", name: "", type: "ZONE", address: "", color: "#F5C400", regularUnitMinutes: "60", regularUnitPrice: "",
  maxRegularUnits: "1", extendedUnitMinutes: "30", extendedUnitPrice: "", maxExtendedUnits: "0", billingStart: "07:00", billingEnd: "21:00",
};

function toForm(z: Zone): ZoneForm {
  return {
    code: z.code, name: z.name, type: z.type, address: z.address ?? "", color: z.color,
    regularUnitMinutes: String(z.regularUnitMinutes), regularUnitPrice: String(z.regularUnitPrice / 100),
    maxRegularUnits: String(z.maxRegularUnits), extendedUnitMinutes: String(z.extendedUnitMinutes),
    extendedUnitPrice: String(z.extendedUnitPrice / 100), maxExtendedUnits: String(z.maxExtendedUnits),
    billingStart: z.billingStart.slice(0, 5), billingEnd: z.billingEnd.slice(0, 5),
  };
}

function toRequest(f: ZoneForm) {
  return {
    code: f.code.toUpperCase(), name: f.name, type: f.type, address: f.address || null, color: f.color,
    regularUnitMinutes: Number(f.regularUnitMinutes), regularUnitPrice: Math.round(Number(f.regularUnitPrice) * 100),
    maxRegularUnits: Number(f.maxRegularUnits), extendedUnitMinutes: Number(f.extendedUnitMinutes),
    extendedUnitPrice: Math.round(Number(f.extendedUnitPrice) * 100), maxExtendedUnits: Number(f.maxExtendedUnits),
    billingStart: f.billingStart, billingEnd: f.billingEnd,
  };
}

export function AdminZonesPage() {
  const qc = useQueryClient();
  const { data: zones } = useZones();
  const [editing, setEditing] = useState<Zone | null>(null);
  const [form, setForm] = useState<ZoneForm>(empty);

  const reset = () => {
    setEditing(null);
    setForm(empty);
  };
  const save = useMutation({
    mutationFn: () => api<Zone>(editing ? `/api/zones/${editing.id}` : "/api/zones", {
      method: editing ? "PUT" : "POST",
      body: JSON.stringify(toRequest(form)),
    }),
    onSuccess: () => {
      reset();
      qc.invalidateQueries({ queryKey: ["zones"] });
    },
  });
  const remove = useMutation({
    mutationFn: (id: string) => api(`/api/zones/${id}`, { method: "DELETE" }),
    onSuccess: () => {
      reset();
      qc.invalidateQueries({ queryKey: ["zones"] });
    },
  });

  const set = (key: keyof ZoneForm) => (e: { target: { value: string } }) =>
    setForm((f) => ({ ...f, [key]: e.target.value }));

  function submit(e: FormEvent) {
    e.preventDefault();
    save.mutate();
  }

  return (
    <>
      <PageTitle>Zone i lokacije</PageTitle>

      <Card className="mb-8">
        <CardHeader>
          <CardTitle className="text-2xl">{editing ? `Izmena: ${editing.name}` : "Nova zona ili lokacija"}</CardTitle>
        </CardHeader>
        <CardContent>
          <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <FormField id="code" label="Šifra (npr. ZONA_II)">
              <Input id="code" value={form.code} onChange={set("code")} maxLength={20} pattern="[A-Za-z0-9_]{2,20}" required />
            </FormField>
            <FormField id="name" label="Naziv">
              <Input id="name" value={form.name} onChange={set("name")} maxLength={100} required />
            </FormField>
            <FormField id="type" label="Vrsta">
              <select id="type" value={form.type} onChange={set("type")}
                      className="flex h-10 w-full rounded-base border-2 border-border bg-secondary-background px-3 text-sm">
                <option value="ZONE">Zona</option>
                <option value="LOCATION">Lokacija</option>
              </select>
            </FormField>
            <FormField id="address" label={form.type === "LOCATION" ? "Adresa" : "Adresa (nije obavezna)"}>
              <Input id="address" value={form.address} onChange={set("address")} maxLength={200}
                     required={form.type === "LOCATION"} />
            </FormField>
            <FormField id="color" label="Boja">
              <Input id="color" type="color" value={form.color} onChange={set("color")} className="p-1" />
            </FormField>
            <FormField id="regularUnitMinutes" label="Regularna jedinica (min, ≥ 30)">
              <Input id="regularUnitMinutes" type="number" min={30} value={form.regularUnitMinutes}
                     onChange={set("regularUnitMinutes")} required />
            </FormField>
            <FormField id="regularUnitPrice" label="Cena regularne jedinice (RSD)">
              <Input id="regularUnitPrice" type="number" min={0.01} step={0.01} value={form.regularUnitPrice}
                     onChange={set("regularUnitPrice")} required />
            </FormField>
            <FormField id="maxRegularUnits" label="Najviše regularnih jedinica">
              <Input id="maxRegularUnits" type="number" min={1} value={form.maxRegularUnits}
                     onChange={set("maxRegularUnits")} required />
            </FormField>
            <FormField id="extendedUnitMinutes" label="Produžena jedinica (min, ≥ 30)">
              <Input id="extendedUnitMinutes" type="number" min={30} value={form.extendedUnitMinutes}
                     onChange={set("extendedUnitMinutes")} required />
            </FormField>
            <FormField id="extendedUnitPrice" label="Cena produžene jedinice (RSD)">
              <Input id="extendedUnitPrice" type="number" min={0.01} step={0.01} value={form.extendedUnitPrice}
                     onChange={set("extendedUnitPrice")} required />
            </FormField>
            <FormField id="maxExtendedUnits" label="Najviše produžetaka (0 = zabranjeno)">
              <Input id="maxExtendedUnits" type="number" min={0} value={form.maxExtendedUnits}
                     onChange={set("maxExtendedUnits")} required />
            </FormField>
            <div className="grid grid-cols-2 gap-3">
              <FormField id="billingStart" label="Naplata od">
                <Input id="billingStart" type="time" value={form.billingStart} onChange={set("billingStart")} required />
              </FormField>
              <FormField id="billingEnd" label="Naplata do">
                <Input id="billingEnd" type="time" value={form.billingEnd} onChange={set("billingEnd")} required />
              </FormField>
            </div>
            <div className="flex flex-wrap items-end gap-3 sm:col-span-2 lg:col-span-3">
              <Button type="submit" disabled={save.isPending}>{editing ? "Sačuvaj izmene" : "Dodaj"}</Button>
              {editing && <Button type="button" variant="neutral" onClick={reset}>Otkaži</Button>}
            </div>
          </form>
          <div className="mt-4"><ErrorBox error={save.error ?? remove.error} /></div>
        </CardContent>
      </Card>

      <Table className="bg-secondary-background">
        <TableHeader>
          <TableRow>
            <TableHead>Naziv</TableHead>
            <TableHead>Regularna jedinica</TableHead>
            <TableHead>Najduže</TableHead>
            <TableHead>Produžena jedinica</TableHead>
            <TableHead>Naplata</TableHead>
            <TableHead />
          </TableRow>
        </TableHeader>
        <TableBody>
          {zones?.map((z) => (
            <TableRow key={z.id}>
              <TableCell>
                <ZoneTag name={z.name} color={z.color} />
                <p className="mt-1 text-xs">{z.code}{z.address && ` · ${z.address}`}</p>
              </TableCell>
              <TableCell>{duration(z.regularUnitMinutes)} · {money(z.regularUnitPrice, z.currency)}</TableCell>
              <TableCell>{duration(z.maxRegularUnits * z.regularUnitMinutes)}</TableCell>
              <TableCell>
                {z.maxExtendedUnits === 0 ? "zabranjena"
                  : `${duration(z.extendedUnitMinutes)} · ${money(z.extendedUnitPrice, z.currency)} · najviše ${z.maxExtendedUnits}`}
              </TableCell>
              <TableCell>{z.billingStart.slice(0, 5)}–{z.billingEnd.slice(0, 5)}</TableCell>
              <TableCell className="text-right">
                <div className="flex justify-end gap-2">
                  <Button size="sm" variant="neutral" onClick={() => { setEditing(z); setForm(toForm(z)); }}>
                    Izmeni
                  </Button>
                  <Button size="sm" variant="neutral" disabled={remove.isPending}
                          onClick={() => confirm(`Obrisati „${z.name}”?`) && remove.mutate(z.id)}>
                    Obriši
                  </Button>
                </div>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </>
  );
}

function FormField({ id, label, children }: { id: string; label: string; children: ReactNode }) {
  return (
    <div className="grid gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      {children}
    </div>
  );
}
