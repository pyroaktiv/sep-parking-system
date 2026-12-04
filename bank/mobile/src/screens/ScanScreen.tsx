import { useRef, useState } from "react";
import { StyleSheet, Text, View } from "react-native";
import { CameraView, useCameraPermissions } from "expo-camera";
import { ApiError, previewQr, type QrPreview } from "../api";
import { errorText } from "../format";
import { Box, Button, ErrorText, colors, styles } from "../ui";

export function ScanScreen({ onScanned, onBack }: {
  onScanned: (payload: string, preview: QrPreview) => void;
  onBack: () => void;
}) {
  const [permission, requestPermission] = useCameraPermissions();
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);
  const handled = useRef(false);

  async function scanned(data: string) {
    if (handled.current) return;
    handled.current = true;
    if (!data.startsWith("K:")) {
      setError(errorText("INVALID_QR"));
      return;
    }
    setChecking(true);
    try {
      onScanned(data, await previewQr(data));
    } catch (e) {
      setError(errorText(e instanceof ApiError ? e.code : ""));
      setChecking(false);
    }
  }

  function again() {
    setError(null);
    handled.current = false;
  }

  if (!permission) return <View style={styles.screen} />;
  if (!permission.granted) {
    return (
      <View style={[styles.screen, styles.content, { justifyContent: "center" }]}>
        <Box>
          <Text style={styles.subtitle}>Za skeniranje QR koda aplikaciji je potreban pristup kameri.</Text>
        </Box>
        <Button title="Dozvoli kameru" onPress={requestPermission} />
        <Button title="Nazad" variant="neutral" onPress={onBack} />
      </View>
    );
  }

  return (
    <View style={styles.screen}>
      <CameraView style={StyleSheet.absoluteFill} facing="back"
                  barcodeScannerSettings={{ barcodeTypes: ["qr"] }}
                  onBarcodeScanned={error || checking ? undefined : ({ data }) => scanned(data)} />
      <View style={local.frame} pointerEvents="none" />
      <View style={[styles.content, local.bottom]}>
        <Box color={colors.main}>
          <Text style={styles.value}>{checking ? "Proveravamo kod…" : "Usmerite kameru ka IPS QR kodu"}</Text>
        </Box>
        <ErrorText message={error} />
        {error && <Button title="Skeniraj ponovo" onPress={again} />}
        <Button title="Nazad" variant="neutral" onPress={onBack} />
      </View>
    </View>
  );
}

const local = StyleSheet.create({
  frame: { position: "absolute", top: "18%", alignSelf: "center", width: 250, height: 250, borderWidth: 4, borderColor: "#fff", borderRadius: 12 },
  bottom: { position: "absolute", left: 0, right: 0, bottom: 24 },
});
