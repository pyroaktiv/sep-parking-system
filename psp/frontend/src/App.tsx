import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";

export default function App() {
  return (
    <main className="mx-auto max-w-3xl px-4 py-16">
      <Card>
        <CardHeader>
          <CardTitle className="text-3xl">
            <span className="rounded-base border-2 border-border bg-main px-2 shadow-shadow">P</span> PSP
          </CardTitle>
        </CardHeader>
        <CardContent>Kostur aplikacije. Vlasnik: Igor (student 1): checkout, klijentski i administratorski portal.</CardContent>
      </Card>
    </main>
  );
}
