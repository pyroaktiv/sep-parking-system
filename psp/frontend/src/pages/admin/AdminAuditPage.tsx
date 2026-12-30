import { useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api } from "@/api/client";
import type { AuditPage } from "@/api/types";
import { ErrorBox, PageTitle } from "@/components/Layout";
import { formatDateTime } from "@/lib/format";

const select = "h-10 rounded-base border-2 border-border bg-secondary-background px-3";

export function AdminAuditPage() {
  const [action, setAction] = useState("");
  const [outcome, setOutcome] = useState("");
  const [page, setPage] = useState(0);

  const actions = useQuery({ queryKey: ["audit-actions"], queryFn: () => api<string[]>("/api/admin/audit/actions") });
  const { data, isLoading, error, refetch, isFetching } = useQuery({
    queryKey: ["audit", action, outcome, page],
    queryFn: () => api<AuditPage>(`/api/admin/audit?${new URLSearchParams({ action, outcome, page: String(page) })}`),
    placeholderData: keepPreviousData,
  });

  return (
    <>
      <PageTitle action={<Button variant="neutral" size="sm" disabled={isFetching} onClick={() => refetch()}>Osveži</Button>}>
        Audit log
      </PageTitle>
      <div className="mb-4 flex flex-wrap gap-4">
        <label className="flex items-center gap-2">
          Akcija
          <select className={select} value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }}>
            <option value="">sve</option>
            {actions.data?.map((a) => <option key={a} value={a}>{a}</option>)}
          </select>
        </label>
        <label className="flex items-center gap-2">
          Ishod
          <select className={select} value={outcome} onChange={(e) => { setOutcome(e.target.value); setPage(0); }}>
            <option value="">svi</option>
            <option value="SUCCESS">uspeh</option>
            <option value="FAILURE">neuspeh</option>
          </select>
        </label>
      </div>
      <ErrorBox error={error ?? actions.error} />
      {isLoading && <p>Učitavanje…</p>}
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Vreme</TableHead>
            <TableHead>Ko</TableHead>
            <TableHead>Akcija</TableHead>
            <TableHead>Ishod</TableHead>
            <TableHead>Nad čim</TableHead>
            <TableHead>Izvor</TableHead>
            <TableHead>Detalji</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {data?.entries.map((e) => (
            <TableRow key={e.id}>
              <TableCell className="whitespace-nowrap">{formatDateTime(e.occurredAt)}</TableCell>
              <TableCell>{e.actorType}<div className="font-mono text-xs">{e.actorId}</div></TableCell>
              <TableCell className="font-heading">{e.action}</TableCell>
              <TableCell>
                <Badge className={e.outcome === "SUCCESS" ? "bg-success text-white" : "bg-danger text-white"}>
                  {e.outcome === "SUCCESS" ? "uspeh" : "neuspeh"}
                </Badge>
              </TableCell>
              <TableCell>{e.entityType ?? "–"}<div className="font-mono text-xs">{e.entityId}</div></TableCell>
              <TableCell className="font-mono text-xs">{e.sourceIp ?? "–"}</TableCell>
              <TableCell className="max-w-64 whitespace-normal break-words font-mono text-xs">
                {e.details ? Object.entries(e.details).map(([key, value]) => (
                  <div key={key}>{key}: {typeof value === "object" ? JSON.stringify(value) : String(value)}</div>
                )) : "–"}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
      {data?.entries.length === 0 && <p className="mt-4">Nema zapisa.</p>}
      <div className="mt-4 flex items-center gap-3">
        <Button variant="neutral" size="sm" disabled={page === 0} onClick={() => setPage(page - 1)}>Noviji</Button>
        <span>strana {page + 1}</span>
        <Button variant="neutral" size="sm" disabled={!data?.hasNext} onClick={() => setPage(page + 1)}>Stariji</Button>
      </div>
    </>
  );
}
