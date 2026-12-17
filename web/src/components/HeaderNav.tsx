import { Disc, FileSpreadsheet, History, LogOut, Store } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { BrandMark } from "./BrandMark";
import type { ServerStatus } from "./LoginView";

export type AppTab = "sala" | "cristales" | "balance" | "movimientos";

interface HeaderNavProps {
  activeTab: AppTab;
  onSelectTab: (tab: AppTab) => void;
  serverStatus: ServerStatus;
}

export function HeaderNav({ activeTab, onSelectTab, serverStatus }: HeaderNavProps) {
  const { user, logout } = useAuth();

  return (
    <header className="topbar">
      <div className="topbar-inner">
        <div className="brand-lockup">
          <BrandMark size={38} />
          <div>
            <p className="brand-title">Óptica Cruz</p>
            <span className="brand-subtitle">Inventario Express</span>
          </div>
        </div>

        <nav className="nav-tabs" aria-label="Navegación principal">
          <button
            type="button"
            className={`nav-tab ${activeTab === "sala" ? "active" : ""}`}
            onClick={() => onSelectTab("sala")}
          >
            <Store size={16} />
            <span>Armazones</span>
          </button>
          <button
            type="button"
            className={`nav-tab ${activeTab === "cristales" ? "active" : ""}`}
            onClick={() => onSelectTab("cristales")}
          >
            <Disc size={16} />
            <span>Cristales</span>
          </button>
          <button
            type="button"
            className={`nav-tab ${activeTab === "balance" ? "active" : ""}`}
            onClick={() => onSelectTab("balance")}
          >
            <FileSpreadsheet size={16} />
            <span>Balance</span>
          </button>
          <button
            type="button"
            className={`nav-tab ${activeTab === "movimientos" ? "active" : ""}`}
            onClick={() => onSelectTab("movimientos")}
          >
            <History size={16} />
            <span>Movimientos</span>
          </button>
        </nav>

        <div className="topbar-meta">
          <span className="status-pill" title="Estado de conexión con la API">
            <span className={`status-dot ${serverStatus}`} />
            {serverStatus === "online" ? "En línea" : serverStatus === "waking" ? "Conectando" : "Sin conexión"}
          </span>

          {user && (
            <span className="user-chip">
              <span>{user.usuario}</span>
              <span className="role-tag">{user.rol}</span>
            </span>
          )}

          <button type="button" className="btn-logout" onClick={logout} title="Cerrar sesión">
            <LogOut size={15} />
            <span>Salir</span>
          </button>
        </div>
      </div>
    </header>
  );
}
