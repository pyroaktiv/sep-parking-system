import { useState, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, post } from "@/api/client";
import type { Vehicle } from "@/api/types";
import { ErrorBox, PageTitle } from "@/components/Layout";

export function useVehicles() {
  return useQuery({ queryKey: ["vehicles"], queryFn: () => api<Vehicle[]>("/api/vehicles") });
}

export function VehiclesPage() {
  const qc = useQueryClient();
  const { data: vehicles } = useVehicles();
  const [plate, setPlate] = useState("");
  const add = useMutation({
    mutationFn: (p: string) => post<Vehicle>("/api/vehicles", { plate: p }),
    onSuccess: () => {
      setPlate("");
      qc.invalidateQueries({ queryKey: ["vehicles"] });
    },
  });
  const remove = useMutation({
    mutationFn: (id: string) => api(`/api/vehicles/${id}`, { method: "DELETE" }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["vehicles"] }),
  });

  function submit(e: FormEvent) {
    e.preventDefault();
    add.mutate(plate);
  }

  return (
    <>
      <PageTitle>Vozila</PageTitle>
      <form onSubmit={submit} className="mb-8 flex flex-wrap items-end gap-3">
        <div className="grid gap-1.5">
          <Label htmlFor="plate">Registarska oznaka</Label>
          <Input id="plate" value={plate} onChange={(e) => setPlate(e.target.value.toUpperCase())}
                 placeholder="NS 123-AB" maxLength={15} required className="w-56 font-mono text-lg" />
        </div>
        <Button type="submit" disabled={add.isPending}>Dodaj vozilo</Button>
      </form>
      <div className="mb-6"><ErrorBox error={add.error ?? remove.error} /></div>

      <ul className="grid gap-3 sm:grid-cols-2">
        {vehicles?.map((v) => (
          <li key={v.id} className="flex items-center justify-between rounded-base border-2 border-border bg-secondary-background p-4 shadow-shadow">
            <span className="rounded-base border-2 border-border bg-white px-3 py-1 font-mono text-xl font-bold">{v.plate}</span>
            <Button variant="neutral" size="sm" onClick={() => remove.mutate(v.id)}>Ukloni</Button>
          </li>
        ))}
      </ul>
      {vehicles?.length === 0 && <p>Još niste dodali nijedno vozilo.</p>}
    </>
  );
}
