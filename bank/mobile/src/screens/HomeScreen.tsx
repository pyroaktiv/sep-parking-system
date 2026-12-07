import { useEffect, useState } from "react";
import { RefreshControl, ScrollView, Text, View } from "react-native";
import { me, type User } from "../api";
import { account, money } from "../format";
import { Box, Button, Row, colors, styles } from "../ui";

export function HomeScreen({ user, onUser, onScan, onLogout }: {
  user: User;
  onUser: (user: User) => void;
  onScan: () => void;
  onLogout: () => void;
}) {
  const [refreshing, setRefreshing] = useState(false);

  async function refresh() {
    setRefreshing(true);
    try {
      onUser(await me());
    } catch {
    } finally {
      setRefreshing(false);
    }
  }

  useEffect(() => {
    refresh();
  }, []);

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.content}
                refreshControl={<RefreshControl refreshing={refreshing} onRefresh={refresh} />}>
      <Box color={colors.main}>
        <Text style={styles.title}>Zdravo, {user.fullName.split(" ")[0]}</Text>
        <Text style={styles.subtitle}>{user.username}</Text>
      </Box>

      <Text style={[styles.title, { fontSize: 20 }]}>Računi</Text>
      {user.accounts.map((a) => (
        <Box key={a.id}>
          <Row label="Broj računa" value={account(a.accountNumber)} />
          <Row label="Raspoloživo" value={money(a.available, a.currency)} big />
        </Box>
      ))}
      {user.accounts.length === 0 && <Text style={styles.subtitle}>Nemate otvorenih računa.</Text>}

      <View style={{ gap: 12, marginTop: 8 }}>
        <Button title="Skeniraj i plati" onPress={onScan} disabled={user.accounts.length === 0} />
        <Button title="Odjava" variant="neutral" onPress={onLogout} />
      </View>
    </ScrollView>
  );
}
