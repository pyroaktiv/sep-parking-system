import { useEffect, useState } from "react";
import { Pressable, ScrollView, Text, View } from "react-native";
import { ApiError, payQr, type Account, type QrPaymentResult, type QrPreview } from "../api";
import { account, countdown, errorText, money } from "../format";
import { Box, Button, ErrorText, Row, colors, styles } from "../ui";

export function ConfirmScreen({ payload, preview, accounts, onDone, onCancel }: {
  payload: string;
  preview: QrPreview;
  accounts: Account[];
  onDone: (result: QrPaymentResult) => void;
  onCancel: () => void;
}) {
  const payable = accounts.filter((a) => a.currency === preview.currency);
  const [accountId, setAccountId] = useState<string | null>(payable[0]?.id ?? null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const remaining = useRemaining(preview.expiresAt);

  async function pay() {
    if (!accountId || busy) return;
    setBusy(true);
    setError(null);
    try {
      onDone(await payQr(payload, accountId));
    } catch (e) {
      setError(errorText(e instanceof ApiError ? e.code : ""));
      setBusy(false);
    }
  }

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.content}>
      <Text style={styles.title}>Potvrda plaćanja</Text>
      <Box color={colors.main}>
        <Row label="Iznos" value={money(preview.amount, preview.currency)} big />
        <Row label="Primalac" value={preview.recipientName} />
        <Row label="Račun primaoca" value={account(preview.recipientAccount)} />
        {preview.purpose && <Row label="Svrha" value={preview.purpose} />}
        {preview.reference && <Row label="Poziv na broj" value={preview.reference} />}
        <Row label="Važi još" value={countdown(remaining)} />
      </Box>

      <Text style={[styles.title, { fontSize: 20 }]}>Plaćate sa računa</Text>
      {payable.map((a) => (
        <Pressable key={a.id} accessibilityRole="radio" accessibilityState={{ selected: a.id === accountId }}
                   onPress={() => setAccountId(a.id)}>
          <Box color={a.id === accountId ? colors.main : colors.surface}>
            <Text style={styles.value}>{account(a.accountNumber)}</Text>
            <Text style={styles.subtitle}>Raspoloživo: {money(a.available, a.currency)}</Text>
          </Box>
        </Pressable>
      ))}
      {payable.length === 0 && <ErrorText message={errorText("UNSUPPORTED_CURRENCY")} />}

      <ErrorText message={error} />
      <View style={{ gap: 12 }}>
        <Button title={`Plati ${money(preview.amount, preview.currency)}`} onPress={pay} busy={busy}
                disabled={!accountId || remaining <= 0} />
        <Button title="Odustani" variant="neutral" onPress={onCancel} disabled={busy} />
      </View>
    </ScrollView>
  );
}

function useRemaining(expiresAt: string): number {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  return new Date(expiresAt).getTime() - now;
}
