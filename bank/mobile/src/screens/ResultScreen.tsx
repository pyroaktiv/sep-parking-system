import { ScrollView, Text, View } from "react-native";
import type { QrPaymentResult } from "../api";
import { errorText, money } from "../format";
import { Box, Button, Row, colors, styles } from "../ui";

export function ResultScreen({ result, onHome, onRetry }: {
  result: QrPaymentResult;
  onHome: () => void;
  onRetry: () => void;
}) {
  const success = result.failureReason === null && result.status === "SUCCESS";
  const canRetry = result.failureReason === "INSUFFICIENT_FUNDS";

  return (
    <ScrollView style={styles.screen} contentContainerStyle={[styles.content, { flexGrow: 1, justifyContent: "center" }]}>
      <Box color={success ? colors.main : colors.danger}>
        <Text style={[styles.title, !success && { color: "#fff" }]}>{success ? "Plaćanje uspešno" : "Plaćanje nije izvršeno"}</Text>
        {!success && <Text style={[styles.value, { color: "#fff" }]}>{errorText(result.failureReason ?? "")}</Text>}
      </Box>
      {success && (
        <Box>
          <Row label="Iznos" value={money(result.amount, result.currency)} big />
          {result.globalTransactionId && <Row label="ID transakcije" value={result.globalTransactionId} />}
          {result.executedAt && <Row label="Vreme" value={new Date(result.executedAt).toLocaleString("sr-Latn-RS")} />}
        </Box>
      )}
      <View style={{ gap: 12 }}>
        {canRetry && <Button title="Izaberi drugi račun" onPress={onRetry} />}
        <Button title="Početna" variant={canRetry ? "neutral" : "main"} onPress={onHome} />
      </View>
    </ScrollView>
  );
}
