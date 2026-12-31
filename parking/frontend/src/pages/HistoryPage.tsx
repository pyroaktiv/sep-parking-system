import { useQuery } from "@tanstack/react-query";
import { Badge } from "@/components/ui/badge";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api } from "@/api/client";
import type { Order } from "@/api/types";
import { PageTitle, ZoneTag } from "@/components/Layout";
import { failureText, formatDateTime, money } from "@/lib/format";

const statusLabel = { PENDING: "u toku", PAID: "plaćeno", FAILED: "neuspešno" } as const;
const statusColor = { PENDING: "bg-warning", PAID: "bg-success text-white", FAILED: "bg-danger text-white" } as const;

export function HistoryPage() {
  const { data: orders, isLoading } = useQuery({ queryKey: ["orders"], queryFn: () => api<Order[]>("/api/orders") });

  return (
    <>
      <PageTitle>Istorija parkiranja i plaćanja</PageTitle>
      {isLoading && <p>Učitavanje…</p>}
      <div className="overflow-x-auto">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>Zona</TableHead>
              <TableHead>Vozilo</TableHead>
              <TableHead>Početak – kraj</TableHead>
              <TableHead>Iznos</TableHead>
              <TableHead>Način</TableHead>
              <TableHead>Status</TableHead>
              <TableHead>Transakcija</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {orders?.map((o) => (
              <TableRow key={o.id}>
                <TableCell><ZoneTag name={o.zoneName} color={o.zoneColor} /></TableCell>
                <TableCell className="font-mono">{o.plate}</TableCell>
                <TableCell>
                  {o.sessionStartsAt && o.sessionEndsAt
                    ? `${formatDateTime(o.sessionStartsAt)} – ${formatDateTime(o.sessionEndsAt).slice(-5)}`
                    : formatDateTime(o.createdAt)}
                  {o.type === "EXTENSION" && <div className="mt-1 text-xs font-heading">produženje {o.minutes} min</div>}
                </TableCell>
                <TableCell className="whitespace-nowrap">{money(o.amount, o.currency)}</TableCell>
                <TableCell>{o.paymentMethod ?? "–"}</TableCell>
                <TableCell>
                  <Badge className={statusColor[o.status]}>{statusLabel[o.status]}</Badge>
                  {o.status === "FAILED" && <div className="mt-1 text-xs">{failureText(o.failureReason)}</div>}
                  {o.refunded && <div className="mt-1 text-xs font-heading">povraćaj novca</div>}
                </TableCell>
                <TableCell className="font-mono text-xs">{o.globalTransactionId ?? "–"}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
      {orders?.length === 0 && <p className="mt-4">Još nema plaćanja.</p>}
    </>
  );
}
