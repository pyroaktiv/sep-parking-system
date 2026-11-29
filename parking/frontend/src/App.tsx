import { Navigate, Route, Routes } from "react-router-dom";
import { Layout } from "./components/Layout";
import { RequireAuth } from "./auth";
import { LoginPage, RegisterPage } from "./pages/AuthPages";
import { HomePage } from "./pages/HomePage";
import { ZonesPage } from "./pages/ZonesPage";
import { VehiclesPage } from "./pages/VehiclesPage";
import { NewParkingPage } from "./pages/NewParkingPage";
import { PaymentResultPage } from "./pages/PaymentResultPage";
import { HistoryPage } from "./pages/HistoryPage";
import { AdminZonesPage } from "./pages/AdminZonesPage";
import { ChangePasswordPage } from "./pages/ChangePasswordPage";

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/prijava" element={<LoginPage />} />
        <Route path="/registracija" element={<RegisterPage />} />
        <Route path="/" element={<RequireAuth role="DRIVER"><HomePage /></RequireAuth>} />
        <Route path="/zone" element={<RequireAuth role="DRIVER"><ZonesPage /></RequireAuth>} />
        <Route path="/vozila" element={<RequireAuth role="DRIVER"><VehiclesPage /></RequireAuth>} />
        <Route path="/parkiranje/novo" element={<RequireAuth role="DRIVER"><NewParkingPage /></RequireAuth>} />
        <Route path="/istorija" element={<RequireAuth role="DRIVER"><HistoryPage /></RequireAuth>} />
        <Route path="/placanje/:ishod" element={<RequireAuth role="DRIVER"><PaymentResultPage /></RequireAuth>} />
        <Route path="/admin/zone" element={<RequireAuth role="ADMIN"><AdminZonesPage /></RequireAuth>} />
        <Route path="/lozinka" element={<RequireAuth><ChangePasswordPage /></RequireAuth>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
