import { useState, type FormEvent } from "react";
import { AlertCircle, CheckCircle2, Lock, Mic, Search, ShieldCheck } from "lucide-react";
import { ApiClientError } from "../api/client";
import { useAuth } from "../context/AuthContext";
import { BrandMark } from "./BrandMark";

export type ServerStatus = "online" | "waking" | "offline";

interface LoginViewProps {
  serverStatus: ServerStatus;
}

export function LoginView({ serverStatus }: LoginViewProps) {
  const { login } = useAuth();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!username.trim() || !password) return;
    setError(null);
    setSubmitting(true);
    try {
      await login({ username: username.trim(), password });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError("No se pudo iniciar sesión. Intenta nuevamente.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="login-page">
      <aside className="login-brand-panel">
        <div className="brand-lockup">
          <BrandMark size={46} />
          <div>
            <p className="brand-title">Óptica Cruz</p>
            <span className="brand-subtitle">Inventario Express</span>
          </div>
        </div>

        <div className="login-hero-copy">
          <span className="login-eyebrow">
            <ShieldCheck size={14} /> Sala de Ventas
          </span>
          <h1>Control de inventario preciso al instante.</h1>
          <p>
            Diseñado para el mostrador: búsqueda predictiva tolerante a errores, ajuste táctil de stock
            y dictado asistido por IA con confirmación segura.
          </p>

          <ul className="login-features">
            <li>
              <Search size={18} color="#5C9CF2" />
              <span>Búsqueda instantánea por marca, código o variante</span>
            </li>
            <li>
              <Mic size={18} color="#5C9CF2" />
              <span>Ingreso, consulta y descuento por voz en español</span>
            </li>
            <li>
              <CheckCircle2 size={18} color="#5C9CF2" />
              <span>Balance valorizado en CLP imprimible y exportable a Excel</span>
            </li>
          </ul>
        </div>

        <div className="status-pill" style={{ width: "fit-content", marginTop: 28 }}>
          <span className={`status-dot ${serverStatus}`} />
          {serverStatus === "online" && "Servidor conectado"}
          {serverStatus === "waking" && "Conectando con servidor..."}
          {serverStatus === "offline" && "Servidor sin respuesta local/remota"}
        </div>
      </aside>

      <main className="login-form-panel">
        <form className="login-card" onSubmit={handleSubmit}>
          <h2>Iniciar sesión</h2>
          <p className="login-card-sub">
            Ingresa con tu usuario de operador. La sesión permanecerá activa en este dispositivo.
          </p>

          {error && (
            <div className="alert alert-error" role="alert">
              <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
              <span>{error}</span>
            </div>
          )}

          <div className="field">
            <label htmlFor="login-username">Usuario</label>
            <input
              id="login-username"
              className="input"
              type="text"
              autoComplete="username"
              autoFocus
              required
              placeholder="Ej. operador"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="login-password">Contraseña</label>
            <input
              id="login-password"
              className="input"
              type="password"
              autoComplete="current-password"
              required
              placeholder="••••••••"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button
            type="submit"
            className="btn btn-primary"
            style={{ width: "100%", marginTop: 8, padding: "14px 16px" }}
            disabled={submitting || !username.trim() || !password}
          >
            <Lock size={17} />
            {submitting ? "Verificando..." : "Entrar a Sala de Ventas"}
          </button>
        </form>
      </main>
    </div>
  );
}
