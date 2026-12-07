import { useState } from "react";
import { KeyboardAvoidingView, Platform, ScrollView, Text } from "react-native";
import { ApiError, login, type User } from "../api";
import { errorText } from "../format";
import { Box, Button, ErrorText, Field, colors, styles } from "../ui";

export function LoginScreen({ onLogin }: { onLogin: (user: User) => void }) {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit() {
    setBusy(true);
    setError(null);
    try {
      onLogin(await login(username.trim(), password));
    } catch (e) {
      setError(errorText(e instanceof ApiError ? e.code : ""));
      setBusy(false);
    }
  }

  return (
    <KeyboardAvoidingView style={styles.screen} behavior={Platform.OS === "ios" ? "padding" : undefined}>
      <ScrollView contentContainerStyle={[styles.content, { flexGrow: 1, justifyContent: "center" }]}>
        <Box color={colors.main}>
          <Text style={styles.title}>BANKA</Text>
          <Text style={styles.subtitle}>Skeniraj i plati</Text>
        </Box>
        <Field label="Korisničko ime" value={username} onChangeText={setUsername} autoCapitalize="none" autoCorrect={false}
               textContentType="username" />
        <Field label="Lozinka" value={password} onChangeText={setPassword} secureTextEntry textContentType="password"
               onSubmitEditing={submit} />
        <ErrorText message={error} />
        <Button title="Prijava" onPress={submit} busy={busy} disabled={!username.trim() || !password} />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}
