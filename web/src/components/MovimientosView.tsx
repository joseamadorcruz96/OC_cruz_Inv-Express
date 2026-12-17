import { useCallback, useEffect, useState } from "react";
import { RefreshCw, RotateCcw } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type { MovimientoStockDTO } from "../types/api";
import { formatDateTimeCL } from "../utils/format";

interface MovimientosViewProps {
  onToast: (message: string, isError?: boolean) => void;
}

export function MovimientosView({ onToast }: MovimientosViewProps) {
  const [items, setItems] = useState<MovimientoStockDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [undoingId, setUndoingId] = useState<number | null>(null);

  const loadMovimientos = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await api.obtenerMovimientos(40);
      setItems(data);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : "No se pudo cargar el historial.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadMovimientos();
  }, [loadMovimientos]);

  async function handleUndo(mov: MovimientoStockDTO) {
    setUndoingId(mov.id);
    try {
      const reversed = -mov.delta;
      const updated = await api.ajustarStock(
        mov.armazonId,
        reversed,
        "DESHACER",
        `Deshacer mov #${mov.id}`
      );
      onToast(`Movimiento revertido: ${updated.marca} ${updated.codigoModelo} (stock ${updated.stock})`);
      await loadMovimientos();
    } catch (err) {
      onToast(
        err instanceof ApiClientError ? err.message : "No se pudo deshacer el movimiento.",
        true
      );
    } finally {
      setUndoingId(null);
    }
  }

  return (
    <main className="container">
      <div className="balance-header">
        <div>
          <h1>Movimientos Recientes</h1>
          <span style={{ fontSize: "0.86rem", color: "var(--ink-600)" }}>
            Auditoría de ingresos, ventas y ajustes por operador (con opción rápida de deshacer)
          </span>
        </div>

        <button type="button" className="btn btn-secondary" onClick={() => void loadMovimientos()}>
          <RefreshCw size={16} />
          <span>Actualizar</span>
        </button>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          <span>{error}</span>
        </div>
      )}

      {loading && items.length === 0 ? (
        <div className="empty-state">
          <p>Cargando historial de movimientos...</p>
        </div>
      ) : items.length === 0 ? (
        <div className="empty-state">
          <h3>Sin movimientos registrados</h3>
          <p>Los ajustes de stock (+1 / -1), creaciones y comandos de voz aparecerán aquí.</p>
        </div>
      ) : (
        <div className="mov-list">
          {items.map((mov) => {
            const isPositive = mov.delta > 0;
            return (
              <div key={mov.id} className="mov-row">
                <div style={{ display: "flex", alignItems: "center", gap: 14 }}>
                  <span className={`delta-pill mono ${isPositive ? "pos" : "neg"}`}>
                    {isPositive ? `+${mov.delta}` : mov.delta}
                  </span>
                  <div>
                    <div>
                      <strong>{mov.marca}</strong>{" "}
                      <span className="mono" style={{ fontWeight: 700 }}>
                        {mov.codigoModelo}
                      </span>
                      {mov.variante && (
                        <span style={{ color: "var(--ink-600)", marginLeft: 8 }}>{mov.variante}</span>
                      )}
                    </div>
                    <div style={{ fontSize: "0.8rem", color: "var(--ink-600)", marginTop: 3 }}>
                      Stock resultante: <strong className="mono">{mov.stockResultante}</strong> ·{" "}
                      <span>{mov.origen}</span> · <span>{mov.usuario}</span> ·{" "}
                      <span>{formatDateTimeCL(mov.creadoEn)}</span>
                      {mov.nota && <span> · “{mov.nota}”</span>}
                    </div>
                  </div>
                </div>

                {mov.origen !== "DESHACER" && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    disabled={undoingId === mov.id}
                    onClick={() => void handleUndo(mov)}
                    title="Aplicar el delta inverso para revertir este ajuste"
                  >
                    <RotateCcw size={14} />
                    <span>{undoingId === mov.id ? "Revirtiendo..." : "Deshacer"}</span>
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}
    </main>
  );
}
