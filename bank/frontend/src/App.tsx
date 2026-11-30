import { Route, Routes } from "react-router-dom";
import { Layout } from "@/components/Layout";
import { PaymentPage } from "@/pages/PaymentPage";

export default function App() {
  return (
    <Layout>
      <Routes>
        <Route path="/pay/:paymentId" element={<PaymentPage />} />
        <Route path="*" element={<p className="mx-auto max-w-md font-heading">Stranica ne postoji.</p>} />
      </Routes>
    </Layout>
  );
}
