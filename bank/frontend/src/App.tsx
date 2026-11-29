import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";

export default function App() {
  return (
    <main className="mx-auto max-w-3xl px-4 py-16">
      <Card>
        <CardHeader>
          <CardTitle className="text-3xl">
            <span className="rounded-base border-2 border-border bg-main px-2 shadow-shadow">B</span> Banka
          </CardTitle>
        </CardHeader>
        <CardContent>Kostur aplikacije. Vlasnik: Aleksandra (student 2) i Milica (student 4): forma za karticu, QR kod, administracija.</CardContent>
      </Card>
    </main>
  );
}
