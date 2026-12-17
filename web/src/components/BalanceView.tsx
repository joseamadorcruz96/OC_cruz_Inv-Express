import { useCallback, useEffect, useMemo, useState } from "react";
import { Download, Printer, RefreshCw } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type { BalanceResponse } from "../types/api";
import { exportBalanceCsv } from "../utils/csv";
import { formatClp, formatDateTimeCL } from "../utils/format";

type StockFilter = "todos" | "bajo" | "agotado";

export function BalanceView() {
  const [balance, setBalance] = useState<BalanceResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [filter, setFilter] = useState<StockFilter>("todos");

  const loadBalance = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await api.obtenerBalance();
      setBalance(data);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : "No se pudo cargar el balance.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadBalance();
  }, [loadBalance]);

  const filteredItems = useMemo(() => {
    if (!balance) return [];
    if (filter === "agotado") return balance.items.filter((i) => i.stock === 0);
    if (filter === "bajo") return balance.items.filter((i) => i.stock > 0 && i.stock <= 1);
    return balance.items;
  }, [balance, filter]);

  return (
    <main className="container">
      {/* Encabezado exclusivo para hoja impresa / PDF */}
      {balance && (
        <div className="print-only-header">
          <div>
            <h1>Óptica Cruz — Balance de Inventario</h1>
            <p>Armazones activos valorizados en pesos chilenos (CLP)</p>
          </div>
          <div style={{ textAlign: "right" }}>
            <p className="mono">Emitido: {formatDateTimeCL(balance.generadoEn)}</p>
          </div>
        </div>
      )}

      <div className="balance-header no-print">
        <div>
          <h1>Balance de Inventario</h1>
          <span style={{ fontSize: "0.86rem", color: "var(--ink-600)" }}>
            {balance ? `Actualizado: ${formatDateTimeCL(balance.generadoEn)}` : "Cargando resumen..."}
          </span>
        </div>

        <div className="balance-actions">
          <button type="button" className="btn btn-secondary" onClick={() => void loadBalance()}>
            <RefreshCw size={16} />
            <span>Actualizar</span>
          </button>

          <button
            type="button"
            className="btn btn-secondary"
            disabled={!balance}
            onClick={() => balance && exportBalanceCsv(balance)}
          >
            <Download size={16} />
            <span>Exportar CSV</span>
          </button>

          <button
            type="button"
            className="btn btn-primary"
            disabled={!balance}
            onClick={() => window.print()}
          >
            <Printer size={16} />
            <span>Imprimir / PDF</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-error no-print" role="alert">
          <span>{error}</span>
        </div>
      )}

      {loading && !balance ? (
        <div className="empty-state">
          <p>Calculando valorización del inventario...</p>
        </div>
      ) : balance ? (
        <>
          <section className="kpi-grid" aria-label="Resumen de valorización">
            <div className="kpi-card featured">
              <div className="kpi-label">Valorización Venta</div>
              <div className="kpi-value mono">{formatClp(balance.valorizacionTotalClp)}</div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Valorización Costo</div>
              <div className="kpi-value mono">{formatClp(balance.valorizacionCostoTotalClp)}</div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Unidades / Modelos</div>
              <div className="kpi-value mono">
                {balance.totalUnidades.toLocaleString("es-CL")}{" "}
                <span style={{ fontSize: "0.95rem", color: "var(--ink-600)", fontWeight: 600 }}>
                  ({balance.totalModelos})
                </span>
              </div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Alertas de reposición</div>
              <div className="kpi-value mono" style={{ fontSize: "1.2rem", marginTop: 4 }}>
                <span style={{ color: "var(--danger-ink)" }}>{balance.sinStockCount} sin stock</span>
                {" · "}
                <span style={{ color: "var(--warn-ink)" }}>{balance.stockBajoCount} bajo</span>
              </div>
            </div>
          </section>

          <div className="filter-pills no-print">
            <button
              type="button"
              className={`filter-pill ${filter === "todos" ? "active" : ""}`}
              onClick={() => setFilter("todos")}
            >
              Todos ({balance.items.length})
            </button>
            <button
              type="button"
              className={`filter-pill ${filter === "bajo" ? "active" : ""}`}
              onClick={() => setFilter("bajo")}
            >
              Stock bajo ({balance.stockBajoCount})
            </button>
            <button
              type="button"
              className={`filter-pill ${filter === "agotado" ? "active" : ""}`}
              onClick={() => setFilter("agotado")}
            >
              Sin stock ({balance.sinStockCount})
            </button>
          </div>

          <section className="table-card">
            <div className="table-scroll">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Marca</th>
                    <th>Código</th>
                    <th>Variante</th>
                    <th>Ubicación</th>
                    <th>Proveedor</th>
                    <th className="num">Costo</th>
                    <th className="num">Precio</th>
                    <th className="num">Stock</th>
                    <th className="num">Sub. Costo</th>
                    <th className="num">Sub. Venta</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredItems.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <strong>{item.marca}</strong>
                      </td>
                      <td className="mono">{item.codigoModelo}</td>
                      <td>{item.variante || "—"}</td>
                      <td>
                        <span className={`loc-badge ${item.ubicacion === "BODEGA" ? "bodega" : "sala"}`}>
                          {item.ubicacion === "BODEGA" ? "Bodega" : "Sala"}
                        </span>
                      </td>
                      <td style={{ color: "var(--ink-600)" }}>{item.proveedor || "—"}</td>
                      <td className="num mono">{formatClp(item.costo)}</td>
                      <td className="num mono">{formatClp(item.precio)}</td>
                      <td className="num mono">
                        <strong
                          style={{
                            color:
                              item.stock === 0
                                ? "var(--danger-ink)"
                                : item.stock <= 1
                                  ? "var(--warn-ink)"
                                  : "inherit",
                          }}
                        >
                          {item.stock}
                        </strong>
                      </td>
                      <td className="num mono">{formatClp(item.subtotalCostoClp)}</td>
                      <td className="num mono">
                        <strong>{formatClp(item.subtotalClp)}</strong>
                      </td>
                    </tr>
                  ))}
                  {filteredItems.length === 0 && (
                    <tr>
                      <td colSpan={10} style={{ textAlign: "center", padding: 28, color: "var(--ink-600)" }}>
                        No hay armazones en este filtro.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </section>
        </>
      ) : null}
    </main>
  );
}
