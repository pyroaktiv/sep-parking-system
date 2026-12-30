import { Route, Routes } from "react-router-dom";
import { CheckoutLayout, PortalLayout } from "@/components/Layout";
import { HomeRedirect, RequireAuth } from "@/auth";
import { CheckoutPage } from "@/pages/CheckoutPage";
import { ReturnPage } from "@/pages/ReturnPage";
import { ChangePasswordPage, LoginPage } from "@/pages/AuthPages";
import { MfaSetupPage } from "@/pages/MfaSetupPage";
import { TransactionsPage } from "@/pages/TransactionsPage";
import { AdminClientsPage } from "@/pages/admin/AdminClientsPage";
import { AdminClientPage } from "@/pages/admin/AdminClientPage";
import { AdminAccountsPage } from "@/pages/admin/AdminAccountsPage";
import { AdminAuditPage } from "@/pages/admin/AdminAuditPage";
import { AdminMethodsPage } from "@/pages/admin/AdminMethodsPage";
import { ClientMerchantsPage } from "@/pages/client/ClientMerchantsPage";

export default function App() {
  return (
    <Routes>
      {/* Checkout za kupca: bez prijave, transakciju identifikuje slučajan UUID iz linka. */}
      <Route element={<CheckoutLayout />}>
        <Route path="/checkout/povratak" element={<ReturnPage />} />
        <Route path="/checkout/:id" element={<CheckoutPage />} />
      </Route>

      {/* Portal za administratora PSP-a i korisnike klijenata. */}
      <Route element={<PortalLayout />}>
        <Route path="/prijava" element={<LoginPage />} />
        <Route path="/lozinka" element={<RequireAuth><ChangePasswordPage /></RequireAuth>} />
        <Route path="/mfa" element={<RequireAuth><MfaSetupPage /></RequireAuth>} />
        <Route path="/admin/klijenti" element={<RequireAuth role="ADMIN"><AdminClientsPage /></RequireAuth>} />
        <Route path="/admin/klijenti/:clientId" element={<RequireAuth role="ADMIN"><AdminClientPage /></RequireAuth>} />
        <Route path="/admin/nalozi" element={<RequireAuth role="ADMIN"><AdminAccountsPage /></RequireAuth>} />
        <Route path="/admin/metode" element={<RequireAuth role="ADMIN"><AdminMethodsPage /></RequireAuth>} />
        <Route path="/admin/transakcije" element={<RequireAuth role="ADMIN"><TransactionsPage scope="admin" /></RequireAuth>} />
        <Route path="/admin/audit" element={<RequireAuth role="ADMIN"><AdminAuditPage /></RequireAuth>} />
        <Route path="/portal" element={<RequireAuth role="CLIENT"><ClientMerchantsPage /></RequireAuth>} />
        <Route path="/portal/transakcije" element={<RequireAuth role="CLIENT"><TransactionsPage scope="client" /></RequireAuth>} />
        <Route path="*" element={<HomeRedirect />} />
      </Route>
    </Routes>
  );
}
