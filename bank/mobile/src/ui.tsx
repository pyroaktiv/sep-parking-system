import type { ReactNode } from "react";
import { ActivityIndicator, Pressable, StyleSheet, Text, TextInput, View, type TextInputProps, type ViewStyle } from "react-native";

export const colors = {
  main: "#5dd39e",
  background: "#e7fff3",
  surface: "#ffffff",
  border: "#000000",
  danger: "#ff4d50",
  text: "#000000",
};

export function Box({ children, style, color = colors.surface }: { children: ReactNode; style?: ViewStyle; color?: string }) {
  return (
    <View style={[styles.boxWrap, style]}>
      <View style={styles.shadow} />
      <View style={[styles.box, { backgroundColor: color }]}>{children}</View>
    </View>
  );
}

export function Button({ title, onPress, disabled, busy, variant = "main" }: {
  title: string;
  onPress: () => void;
  disabled?: boolean;
  busy?: boolean;
  variant?: "main" | "neutral" | "danger";
}) {
  const background = variant === "main" ? colors.main : variant === "danger" ? colors.danger : colors.surface;
  return (
    <Pressable accessibilityRole="button" disabled={disabled || busy} onPress={onPress}
               style={({ pressed }) => [styles.buttonWrap, (disabled || busy) && styles.disabled, pressed && styles.pressed]}>
      <View style={styles.shadow} />
      <View style={[styles.button, { backgroundColor: background }]}>
        {busy ? <ActivityIndicator color={colors.text} /> : <Text style={styles.buttonText}>{title}</Text>}
      </View>
    </Pressable>
  );
}

export function Field({ label, ...props }: { label: string } & TextInputProps) {
  return (
    <View style={styles.field}>
      <Text style={styles.label}>{label}</Text>
      <TextInput style={styles.input} placeholderTextColor="#666" {...props} />
    </View>
  );
}

export function ErrorText({ message }: { message: string | null }) {
  if (!message) return null;
  return <Box color={colors.danger}><Text style={styles.errorText}>{message}</Text></Box>;
}

export function Row({ label, value, big }: { label: string; value: string; big?: boolean }) {
  return (
    <View style={styles.row}>
      <Text style={styles.label}>{label}</Text>
      <Text style={big ? styles.big : styles.value}>{value}</Text>
    </View>
  );
}

export const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.background },
  content: { padding: 20, gap: 16 },
  title: { fontSize: 28, fontWeight: "800", color: colors.text },
  subtitle: { fontSize: 16, color: colors.text },
  boxWrap: { marginRight: 4, marginBottom: 4 },
  shadow: { position: "absolute", top: 4, left: 4, right: -4, bottom: -4, backgroundColor: colors.border, borderRadius: 6 },
  box: { borderWidth: 3, borderColor: colors.border, borderRadius: 6, padding: 16, gap: 8 },
  buttonWrap: { marginRight: 4, marginBottom: 4 },
  button: { borderWidth: 3, borderColor: colors.border, borderRadius: 6, paddingVertical: 14, alignItems: "center" },
  buttonText: { fontSize: 17, fontWeight: "800", color: colors.text },
  disabled: { opacity: 0.5 },
  pressed: { transform: [{ translateX: 2 }, { translateY: 2 }] },
  field: { gap: 6 },
  label: { fontSize: 14, fontWeight: "600", color: colors.text },
  input: { borderWidth: 3, borderColor: colors.border, borderRadius: 6, backgroundColor: colors.surface, padding: 12, fontSize: 16, color: colors.text },
  errorText: { color: "#fff", fontWeight: "800", fontSize: 15 },
  row: { gap: 2 },
  value: { fontSize: 17, fontWeight: "700", color: colors.text },
  big: { fontSize: 30, fontWeight: "900", color: colors.text },
});
