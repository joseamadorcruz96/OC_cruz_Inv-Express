import { useCallback, useEffect, useState } from "react";
import { ChevronDown, ChevronUp, History, Layers, RefreshCw, RotateCcw } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type {
  AmbitoEdicion,
  LoteModificacionCompletoDTO,
  LoteModificacionDTO,
  MovimientoStockDTO,
} from "../types/api";
import { formatClp, formatDateTimeCL } from "../utils/format";

interface MovimientosViewProps {
  onToast: (message: string, isError?: boolean) => void;
}

type HistorySubTab = "snapshots" | "individuales";

function formatSnapshotPrice(snap: Record<string, unknown> | null, ambito: AmbitoEdicion): string {
  if (!snap) return "— (nuevo)";
  const raw = ambito === "CRISTALES" ? snap.precioVenta : snap.precio;
  if (typeof raw === "number") return formatClp(raw);
  return "—";
}

export function MovimientosView({ onToast }: MovimientosViewProps) {
  const [subTab, setSubTab] = useState<HistorySubTab>("snapshots");
  const [ambitoFilter, setAmbitoFilter] = useState<AmbitoEdicion | "">("");

  // Lotes con snapshots
  const [lotes, setLotes] = useState<LoteModificacionDTO[]>([]);
  const [lotesLoading, setLotesLoading] = useState(true);
  const [lotesError, setLotesError] = useState<string | null>(null);

  const [expandedLoteId, setExpandedLoteId] = useState<number | null>(null);
  const [detailsCache, setDetailsCache] = useState<Record<number, LoteModificacionCompletoDTO>>({});
  const [loadingDetailId, setLoadingDetailId] = useState<number | null>(null);
  const [confirmRevertId, setConfirmRevertId] = useState<number | null>(null);
  const [revertingId, setRevertingId] = useState<number | null>(null);

  // Movimientos individuales (auditoría granular)
  const [items, setItems] = useState<MovimientoStockDTO[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [undoingId, setUndoingId] = useState<number | null>(null);

  const loadLotes = useCallback(async () => {
    setLotesLoading(true);
    setLotesError(null);
    try {
      const data = await api.listarHistorialLotes(ambitoFilter || undefined, 50);
      setLotes(data);
    } catch (err) {
      setLotesError(
        err instanceof ApiClientError ? err.message : "No se pudo cargar el historial de ediciones."
      );
    } finally {
      setLotesLoading(false);
    }
  }, [ambitoFilter]);

  const loadMovimientos = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await api.obtenerMovimientos(50);
      setItems(data);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : "No se pudo cargar los movimientos.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (subTab === "snapshots") {
      void loadLotes();
    } else {
      void loadMovimientos();
    }
  }, [subTab, loadLotes, loadMovimientos]);

  async function toggleExpandLote(loteId: number) {
    if (expandedLoteId === loteId) {
      setExpandedLoteId(null);
      return;
    }
    setExpandedLoteId(loteId);
    if (!detailsCache[loteId]) {
      setLoadingDetailId(loteId);
      try {
        const full = await api.obtenerDetalleLote(loteId);
        setDetailsCache((prev) => ({ ...prev, [loteId]: full }));
      } catch (err) {
        onToast(
          err instanceof ApiClientError ? err.message : "No se pudo cargar el detalle del snapshot.",
          true
        );
      } finally {
        setLoadingDetailId(null);
      }
    }
  }

  async function handleRevertLote(loteId: number) {
    setRevertingId(loteId);
    try {
      const updated = await api.revertirLote(loteId);
      setLotes((prev) => prev.map((l) => (l.id === loteId ? updated : l)));
      setConfirmRevertId(null);
      onToast(`Lote #${loteId} revertido correctamente desde su snapshot anterior.`);
    } catch (err) {
      onToast(
        err instanceof ApiClientError ? err.message : "No se pudo revertir el lote.",
        true
      );
    } finally {
      setRevertingId(null);
    }
  }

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
    <main className="container container-wide">
      <div className="balance-header">
        <div>
          <h1>Historial de Modificaciones</h1>
          <span style={{ fontSize: "0.86rem", color: "var(--ink-600)" }}>
            Copias exactas (snapshots) del estado previo de la BD antes de cada edición manual, con
            reversión segura.
          </span>
        </div>

        <div style={{ display: "flex", gap: 10, alignItems: "center", flexWrap: "wrap" }}>
          <div className="segmented-pills" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={subTab === "snapshots"}
              className={`seg-pill ${subTab === "snapshots" ? "active" : ""}`}
              onClick={() => setSubTab("snapshots")}
            >
              <Layers size={15} />
              <span>Lotes y Snapshots</span>
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={subTab === "individuales"}
              className={`seg-pill ${subTab === "individuales" ? "active" : ""}`}
              onClick={() => setSubTab("individuales")}
            >
              <History size={15} />
              <span>Movimientos Armazones</span>
            </button>
          </div>

          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => (subTab === "snapshots" ? void loadLotes() : void loadMovimientos())}
          >
            <RefreshCw size={16} />
            <span>Actualizar</span>
          </button>
        </div>
      </div>

      {subTab === "snapshots" ? (
        <>
          <div className="filter-pills">
            {(["", "CRISTALES", "ARMAZONES"] as const).map((amb) => (
              <button
                key={amb || "all"}
                type="button"
                className={`filter-pill ${ambitoFilter === amb ? "active" : ""}`}
                onClick={() => setAmbitoFilter(amb)}
              >
                {amb === "" ? "Todos" : amb === "CRISTALES" ? "Cristales" : "Armazones"}
              </button>
            ))}
          </div>

          {lotesError && (
            <div className="alert alert-error" role="alert">
              <span>{lotesError}</span>
            </div>
          )}

          {lotesLoading && lotes.length === 0 ? (
            <div className="empty-state">
              <p>Cargando historial de lotes y snapshots...</p>
            </div>
          ) : lotes.length === 0 ? (
            <div className="empty-state">
              <h3>Sin lotes registrados aún</h3>
              <p>
                Cuando uses <strong>Habilitar edición → Finalizar edición</strong> en las tablas de
                Cristales o Armazones, cada lote quedará respaldado aquí con su estado anterior.
              </p>
            </div>
          ) : (
            <div className="mov-list">
              {lotes.map((lote) => {
                const isExpanded = expandedLoteId === lote.id;
                const detail = detailsCache[lote.id];
                const isPos = lote.deltaNeto >= 0;

                return (
                  <article
                    key={lote.id}
                    className={`snapshot-card ${lote.revertido ? "reverted" : ""}`}
                  >
                    <div className="snapshot-card-head">
                      <div style={{ display: "flex", alignItems: "center", gap: 12, flexWrap: "wrap" }}>
                        <span className={`delta-pill mono ${isPos ? "pos" : "neg"}`}>
                          {isPos ? `+${lote.deltaNeto}` : lote.deltaNeto}
                        </span>
                        <div>
                          <div style={{ display: "flex", alignItems: "center", gap: 8, flexWrap: "wrap" }}>
                            <strong className="mono">Lote #{lote.id}</strong>
                            <span className="brand-badge" style={{ marginBottom: 0 }}>
                              {lote.ambito}
                            </span>
                            <span className="type-badge">
                              {lote.totalItemsModificados} ítem(s)
                            </span>
                            {lote.revertido && (
                              <span className="stock-badge low" style={{ marginTop: 0 }}>
                                Revertido por {lote.revertidoPor}
                              </span>
                            )}
                          </div>
                          <div style={{ fontSize: "0.82rem", color: "var(--ink-600)", marginTop: 4 }}>
                            Operador: <strong>{lote.usuario}</strong> · {formatDateTimeCL(lote.creadoEn)}
                            {lote.nota ? ` · "${lote.nota}"` : ""}
                          </div>
                        </div>
                      </div>

                      <div style={{ display: "flex", gap: 8, alignItems: "center", flexWrap: "wrap" }}>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => void toggleExpandLote(lote.id)}
                        >
                          {isExpanded ? <ChevronUp size={15} /> : <ChevronDown size={15} />}
                          <span>{isExpanded ? "Ocultar snapshot" : "Ver snapshot"}</span>
                        </button>

                        {!lote.revertido &&
                          (confirmRevertId === lote.id ? (
                            <div style={{ display: "flex", gap: 6 }}>
                              <button
                                type="button"
                                className="btn btn-danger-ghost btn-sm"
                                disabled={revertingId === lote.id}
                                onClick={() => void handleRevertLote(lote.id)}
                              >
                                {revertingId === lote.id
                                  ? "Revirtiendo..."
                                  : "Confirmar reversión"}
                              </button>
                              <button
                                type="button"
                                className="btn btn-secondary btn-sm"
                                onClick={() => setConfirmRevertId(null)}
                              >
                                Cancelar
                              </button>
                            </div>
                          ) : (
                            <button
                              type="button"
                              className="btn btn-danger-ghost btn-sm"
                              onClick={() => setConfirmRevertId(lote.id)}
                              title="Restaurar los valores exactos guardados en el estado anterior"
                            >
                              <RotateCcw size={14} />
                              <span>Revertir lote</span>
                            </button>
                          ))}
                      </div>
                    </div>

                    {isExpanded && (
                      <div className="snapshot-detail-box">
                        {loadingDetailId === lote.id ? (
                          <p style={{ color: "var(--ink-600)", margin: 0 }}>
                            Cargando snapshot previo de la base de datos...
                          </p>
                        ) : detail ? (
                          <div className="table-scroll">
                            <table className="data-table snapshot-table">
                              <thead>
                                <tr>
                                  <th>Producto</th>
                                  <th className="num">Stock Antes</th>
                                  <th className="num">Delta</th>
                                  <th className="num">Stock Después</th>
                                  <th className="num">Precio Antes</th>
                                  <th className="num">Precio Después</th>
                                </tr>
                              </thead>
                              <tbody>
                                {detail.detalles.map((d) => (
                                  <tr key={d.id}>
                                    <td>
                                      <strong>{d.etiqueta}</strong>
                                      {d.estadoAnterior === null && (
                                        <span className="type-badge" style={{ marginLeft: 8 }}>
                                          Creado en este lote
                                        </span>
                                      )}
                                    </td>
                                    <td className="num mono">{d.stockAnterior}</td>
                                    <td className="num mono">
                                      <strong
                                        style={{
                                          color:
                                            d.deltaStock >= 0
                                              ? "var(--ok-ink)"
                                              : "var(--danger-ink)",
                                        }}
                                      >
                                        {d.deltaStock >= 0 ? `+${d.deltaStock}` : d.deltaStock}
                                      </strong>
                                    </td>
                                    <td className="num mono">
                                      <strong>{d.stockResultante}</strong>
                                    </td>
                                    <td className="num mono">
                                      {formatSnapshotPrice(d.estadoAnterior, lote.ambito)}
                                    </td>
                                    <td className="num mono">
                                      {formatSnapshotPrice(d.estadoPosterior, lote.ambito)}
                                    </td>
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        ) : null}
                      </div>
                    )}
                  </article>
                );
              })}
            </div>
          )}
        </>
      ) : (
        <>
          {error && (
            <div className="alert alert-error" role="alert">
              <span>{error}</span>
            </div>
          )}

          {loading && items.length === 0 ? (
            <div className="empty-state">
              <p>Cargando movimientos individuales...</p>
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
        </>
      )}
    </main>
  );
}
