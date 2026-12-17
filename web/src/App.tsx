import { useCallback, useEffect, useRef, useState } from "react";
import { api } from "./api/client";
import { BalanceView } from "./components/BalanceView";
import { CristalesView } from "./components/CristalesView";
import { HeaderNav, type AppTab } from "./components/HeaderNav";
import { LoginView, type ServerStatus } from "./components/LoginView";
import { MovimientosView } from "./components/MovimientosView";
import { SalaVentasView } from "./components/SalaVentasView";
import { AuthProvider, useAuth } from "./context/AuthContext";

function AuthenticatedApp() {
  const { user, checking } = useAuth();
  const [activeTab, setActiveTab] = useState<AppTab>("sala");
  const [serverStatus, setServerStatus] = useState<ServerStatus>("waking");
  const [toast, setToast] = useState<{ message: string; isError: boolean } | null>(null);
  const toastTimer = useRef<number | null>(null);

  const showToast = useCallback((message: string, isError = false) => {
    setToast({ message, isError });
    if (toastTimer.current) {
      window.clearTimeout(toastTimer.current);
    }
    toastTimer.current = window.setTimeout(() => setToast(null), 3600);
  }, []);

  // Chequeo inicial y periódico de salud del backend (útil en capa gratuita con cold start)
  useEffect(() => {
    let active = true;
    const ping = async () => {
      try {
        await api.health();
        if (active) setServerStatus("online");
      } catch {
        if (active) setServerStatus("offline");
      }
    };
    void ping();
    const interval = window.setInterval(() => void ping(), 60_000);
    return () => {
      active = false;
      window.clearInterval(interval);
    };
  }, []);

  if (checking) {
    return (
      <div className="app-shell" style={{ alignItems: "center", justifyContent: "center" }}>
        <p style={{ color: "var(--blue-900)", fontWeight: 700 }}>Verificando sesión...</p>
      </div>
    );
  }

  if (!user) {
    return <LoginView serverStatus={serverStatus} />;
  }

  return (
    <div className="app-shell">
      <HeaderNav activeTab={activeTab} onSelectTab={setActiveTab} serverStatus={serverStatus} />

      {activeTab === "sala" && <SalaVentasView onToast={showToast} />}
      {activeTab === "cristales" && <CristalesView onToast={showToast} />}
      {activeTab === "balance" && <BalanceView />}
      {activeTab === "movimientos" && <MovimientosView onToast={showToast} />}

      {toast && (
        <div className={`toast ${toast.isError ? "error" : ""}`} role="status" aria-live="polite">
          <span>{toast.message}</span>
        </div>
      )}
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <AuthenticatedApp />
    </AuthProvider>
  );
}
