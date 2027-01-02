import { useQuery } from "@tanstack/react-query";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api } from "@/api/client";
import type { Transaction } from "@/api/types";
import { ErrorBox, PageTitle } from "@/components/Layout";
import { formatDateTime, money, statusColor, statusLabel } from "@/lib/format";

const webhookLabel = { PENDING: "čeka slanje", DELIVERED: "isporučen", FAILED: "nije isporučen" } as const;

const refundLabel = { REQUESTED: "u toku", COMPLETED: "vraćeno", FAILED: "nije uspeo" } as const;
const refundColor = { REQUESTED: "bg-warning", COMPLETED: "bg-success text-white", FAILED: "bg-danger text-white" } as const;

/** Pregled transakcija sa statusom povraćaja i isporuke obaveštenja: administrator vidi sve, klijent samo svoje. */
export function TransactionsPage({ scope }: { scope: "admin" | "client" }) {
  const { data, isLoading, error, refetch, isFetching } = useQuery({
    queryKey: ["transactions", scope],
    queryFn: () => api<Transaction[]>(scope === "admin" ? "/api/admin/transactions" : "/api/client/transactions"),
    refetchInterval: 10_000,
  });

  return (
    <>
      <PageTitle action={<Button variant="neutral" size="sm" disabled={isFetching} onClick={() => refetch()}>Osveži</Button>}>
        Transakcije
      </PageTitle>
      <ErrorBox error={error} />
      {isLoading && <p>Učitavanje…</p>}
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Kreirana</TableHead>
            <TableHead>Prodavac</TableHead>
            <TableHead>Nalog prodavca</TableHead>
            <TableHead>Iznos</TableHead>
            <TableHead>Način</TableHead>
            <TableHead>Status</TableHead>
            <TableHead>STAN / GLOBAL_TRANSACTION_ID</TableHead>
            <TableHead>Povraćaj</TableHead>
            <TableHead>Webhook</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {data?.map((t) => (
            <TableRow key={t.id} className={t.refundStatus === "FAILED" ? "bg-danger/20" : undefined}>
              <TableCell className="whitespace-nowrap">{formatDateTime(t.createdAt)}</TableCell>
              <TableCell>{t.merchantName}<div className="font-mono text-xs">{t.merchantCode}</div></TableCell>
              <TableCell className="font-mono text-xs">{t.merchantOrderId}</TableCell>
              <TableCell className="whitespace-nowrap">{money(t.amount, t.currency)}</TableCell>
              <TableCell>{t.paymentMethod ?? "–"}</TableCell>
              <TableCell>
                <Badge className={statusColor[t.status]}>{statusLabel[t.status]}</Badge>
                {t.failureReason && <div className="mt-1 text-xs">{t.failureReason}</div>}
              </TableCell>
              <TableCell className="font-mono text-xs">
                {t.stan ?? "–"}<div>{t.globalTransactionId ?? ""}</div>
              </TableCell>
              <TableCell className="text-xs">
                {t.refundStatus ? <Badge className={refundColor[t.refundStatus]}>{refundLabel[t.refundStatus]}</Badge> : "–"}
                {t.refundStatus === "FAILED" && scope === "admin" && <div className="mt-1 font-heading">vratiti ručno</div>}
                {t.externalRefundId && <div className="mt-1 font-mono">{t.externalRefundId}</div>}
              </TableCell>
              <TableCell className="text-xs">
                {t.webhookStatus ? webhookLabel[t.webhookStatus] : "–"}
                {t.webhookAttempts > 0 && <div>pokušaja: {t.webhookAttempts}</div>}
                {t.webhookLastError && <div className="max-w-48 truncate" title={t.webhookLastError}>{t.webhookLastError}</div>}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
      {data?.length === 0 && <p className="mt-4">Još nema transakcija.</p>}
    </>
  );
}
