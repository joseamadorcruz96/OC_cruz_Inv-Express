import { useMemo, useState } from "react";
import { ArrowRight, Glasses, Search, X } from "lucide-react";
import type { ResumenMarcaArmazonDTO } from "../types/api";
import { formatClp } from "../utils/format";

interface ArmazonesResumenViewProps {
  resumen: ResumenMarcaArmazonDTO[];
  loading: boolean;
  error: string | null;
  onSelectBrand: (marcaId: number) => void;
}

export function ArmazonesResumenView({
  resumen,
  loading,
  error,
  onSelectBrand,
}: ArmazonesResumenViewProps) {
  const [brandQuery, setBrandQuery] = useState("");

  const filtered = useMemo(() => {
    const q = brandQuery.trim().toLowerCase();
    if (!q) return resumen;
    return resumen.filter((r) => r.marca.toLowerCase().includes(q));
  }, [resumen, brandQuery]);

  const totals = useMemo(() => {
    let modelos = 0;
    let unidades = 0;
    let costo = 0;
    let venta = 0;
    for (const r of resumen) {
      modelos += r.totalModelos;
      unidades += r.totalUnidades;
      costo += r.valorizacionCostoClp;
      venta += r.valorizacionVentaClp;
    }
    return { modelos, unidades, costo, venta };
  }, [resumen]);

  if (error) {
    return (
      <div className="alert alert-error" role="alert">
        <span>{error}</span>
      </div>
    );
  }

  if (loading && resumen.length === 0) {
    return (
      <div className="empty-state">
        <p>Calculando resumen de armazones por marca...</p>
      </div>
    );
  }

  if (resumen.length === 0) {
    return (
      <div className="empty-state">
        <Glasses size={36} color="#194D96" />
        <h3>Sin armazones cargados</h3>
        <p>Agrega armazones o carga el SQL preliminar para ver el resumen por marca.</p>
      </div>
    );
  }

  return (
    <section>
      <div className="kpi-grid" aria-label="Totales globales de armazones">
        <div className="kpi-card featured">
          <div className="kpi-label">Total Unidades (Armazones)</div>
          <div className="kpi-value mono">{totals.unidades.toLocaleString("es-CL")}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Costo Total Inventario</div>
          <div className="kpi-value mono">{formatClp(totals.costo)}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Modelos Activos</div>
          <div className="kpi-value mono">{totals.modelos.toLocaleString("es-CL")}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Marcas con Inventario</div>
          <div className="kpi-value mono">{resumen.length}</div>
        </div>
      </div>

      <div className="search-box" style={{ marginBottom: 16, maxWidth: 420 }}>
        <Search size={18} className="search-icon" />
        <input
          type="search"
          className="search-input"
          style={{ paddingTop: 11, paddingBottom: 11, fontSize: "0.95rem" }}
          placeholder={`Filtrar entre ${resumen.length} marcas...`}
          value={brandQuery}
          onChange={(e) => setBrandQuery(e.target.value)}
        />
        {brandQuery && (
          <button
            type="button"
            className="search-clear"
            onClick={() => setBrandQuery("")}
            aria-label="Limpiar filtro de marcas"
          >
            <X size={14} />
          </button>
        )}
      </div>

      <div className="brand-summary-grid">
        {filtered.map((item) => (
          <button
            key={item.marcaId}
            type="button"
            className="subgroup-card brand-summary-card"
            onClick={() => onSelectBrand(item.marcaId)}
            title={`Abrir tabla Excel de ${item.marca}`}
          >
            <div className="subgroup-card-top">
              <span className="subgroup-title">{item.marca}</span>
              <ArrowRight size={15} className="subgroup-arrow" />
            </div>

            <div className="subgroup-metrics">
              <div>
                <span className="metric-label">Unidades</span>
                <div className="metric-val mono">{item.totalUnidades.toLocaleString("es-CL")}</div>
              </div>
              <div>
                <span className="metric-label">Costo total</span>
                <div className="metric-val mono">{formatClp(item.valorizacionCostoClp)}</div>
              </div>
              <div>
                <span className="metric-label">Modelos</span>
                <div className="metric-sub mono">{item.totalModelos}</div>
              </div>
            </div>

            <div className="brand-split-line">
              <span>Sala: <strong className="mono">{item.unidadesSala}</strong></span>
              <span>·</span>
              <span>Bodega: <strong className="mono">{item.unidadesBodega}</strong></span>
            </div>
          </button>
        ))}
      </div>
    </section>
  );
}
