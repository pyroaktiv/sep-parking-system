import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Navigate, useLocation } from "react-router-dom";
import type { ReactNode } from "react";
import { api, ApiError, post } from "./api/client";
import type { Me, Role } from "./api/types";

export function useMe() {
  return useQuery<Me | null>({
    queryKey: ["me"],
    queryFn: async () => {
      try {
        return await api<Me>("/api/auth/me");
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) return null;
        throw e;
      }
    },
    staleTime: 60_000,
  });
}

export function useLogout() {
  const qc = useQueryClient();
  return async () => {
    await post("/api/auth/logout");
    qc.clear();
    window.location.href = "/prijava";
  };
}

/** Pun pristup portalu: promenjena početna lozinka i podešen MFA. */
export const isReady = (me: Me) => !me.mustChangePassword && me.mfaEnabled;

export function homeFor(me: Me): string {
  if (me.mustChangePassword) return "/lozinka";
  if (!me.mfaEnabled) return "/mfa";
  return me.role === "ADMIN" ? "/admin/klijenti" : "/portal";
}

export function RequireAuth({ role, children }: { role?: Role; children: ReactNode }) {
  const { data: me, isLoading } = useMe();
  const location = useLocation();
  if (isLoading) return <p className="p-8 font-heading">Učitavanje…</p>;
  if (!me) return <Navigate to="/prijava" replace state={{ from: location.pathname + location.search }} />;
  if (role && (!isReady(me) || me.role !== role)) return <Navigate to={homeFor(me)} replace />;
  return <>{children}</>;
}

export function HomeRedirect() {
  const { data: me, isLoading } = useMe();
  if (isLoading) return <p className="p-8 font-heading">Učitavanje…</p>;
  return <Navigate to={me ? homeFor(me) : "/prijava"} replace />;
}
