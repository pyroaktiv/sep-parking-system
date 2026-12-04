import { useEffect, useState } from "react";
import { SafeAreaProvider, SafeAreaView } from "react-native-safe-area-context";
import { StatusBar } from "expo-status-bar";
import { logout, setUnauthorizedHandler, type QrPaymentResult, type QrPreview, type User } from "./src/api";
import { ConfirmScreen } from "./src/screens/ConfirmScreen";
import { HomeScreen } from "./src/screens/HomeScreen";
import { LoginScreen } from "./src/screens/LoginScreen";
import { ResultScreen } from "./src/screens/ResultScreen";
import { ScanScreen } from "./src/screens/ScanScreen";
import { styles } from "./src/ui";

type Screen =
  | { name: "home" }
  | { name: "scan" }
  | { name: "confirm"; payload: string; preview: QrPreview }
  | { name: "result"; payload: string; preview: QrPreview; result: QrPaymentResult };

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [screen, setScreen] = useState<Screen>({ name: "home" });

  useEffect(() => {
    setUnauthorizedHandler(() => {
      setUser(null);
      setScreen({ name: "home" });
    });
  }, []);

  async function signOut() {
    await logout().catch(() => undefined);
    setUser(null);
    setScreen({ name: "home" });
  }

  let content;
  if (!user) {
    content = <LoginScreen onLogin={(u) => { setUser(u); setScreen({ name: "home" }); }} />;
  } else if (screen.name === "scan") {
    content = <ScanScreen onBack={() => setScreen({ name: "home" })}
                          onScanned={(payload, preview) => setScreen({ name: "confirm", payload, preview })} />;
  } else if (screen.name === "confirm") {
    content = <ConfirmScreen payload={screen.payload} preview={screen.preview} accounts={user.accounts}
                             onCancel={() => setScreen({ name: "home" })}
                             onDone={(result) => setScreen({ ...screen, name: "result", result })} />;
  } else if (screen.name === "result") {
    content = <ResultScreen result={screen.result} onHome={() => setScreen({ name: "home" })}
                            onRetry={() => setScreen({ name: "confirm", payload: screen.payload, preview: screen.preview })} />;
  } else {
    content = <HomeScreen user={user} onUser={setUser} onScan={() => setScreen({ name: "scan" })} onLogout={signOut} />;
  }

  return (
    <SafeAreaProvider>
      <SafeAreaView style={styles.screen}>
        <StatusBar style="dark" />
        {content}
      </SafeAreaView>
    </SafeAreaProvider>
  );
}
