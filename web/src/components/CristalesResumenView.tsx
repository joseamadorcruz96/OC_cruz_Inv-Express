import { ArrowRight, Layers } from "lucide-react";
import type {
  BaseOptica,
  MaterialCristal,
  ResumenCristalesResponse,
  TratamientoCristal,
} from "../types/api";
import { formatClp } from "../utils/format";

export interface CristalSelectionPreset {
  material: MaterialCristal;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
}

interface CristalesResumenViewProps {
  resumen: ResumenCristalesResponse | null;
  loading: boolean;
  error: string | null;
  onSelectGroup: (preset: CristalSelectionPreset) => void;
}

export function CristalesResumenView({
  resumen,
  loading,
  error,
  onSelectGroup,
}: CristalesResumenViewProps) {
  if (error) {
    return (
      <div className="alert alert-error" role="alert">
        <span>{error}</span>
      </div>
    );
  }

  if (loading && !resumen) {
    return (
      <div className="empty-state">
        <p>Calculando resumen de cristales por material y tratamientos...</p>
      </div>
    );
  }

  if (!resumen || resumen.materiales.length === 0) {
    return (
      <div className="empty-state">
        <Layers size={36} color="#194D96" />
        <h3>Sin cristales cargados</h3>
        <p>Registra cristales o carga el SQL preliminar para ver el resumen agrupado.</p>
      </div>
    );
  }

  return (
    <section>
      <div className="kpi-grid" aria-label="Totales globales de cristales">
        <div className="kpi-card featured">
          <div className="kpi-label">Total Unidades (Cristales)</div>
          <div className="kpi-value mono">{resumen.totalUnidades.toLocaleString("es-CL")}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Costo Total Inventario</div>
          <div className="kpi-value mono">{formatClp(resumen.valorizacionCostoTotalClp)}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">SKUs Ópticos Activos</div>
          <div className="kpi-value mono">{resumen.totalSkus.toLocaleString("es-CL")}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Materiales Activos</div>
          <div className="kpi-value mono">{resumen.materiales.length}</div>
        </div>
      </div>

      <div className="material-summary-stack">
        {resumen.materiales.map((mat) => (
          <article key={mat.material} className="material-summary-card">
            <div className="material-summary-head">
              <div>
                <span className="material-eyebrow">Material</span>
                <h2>{mat.materialEtiqueta}</h2>
              </div>

              <div className="material-summary-totals">
                <div className="total-pill">
                  <span className="total-pill-label">Total unidades</span>
                  <strong className="mono">{mat.totalUnidades.toLocaleString("es-CL")}</strong>
                </div>
                <div className="total-pill cost">
                  <span className="total-pill-label">Costo total</span>
                  <strong className="mono">{formatClp(mat.valorizacionCostoClp)}</strong>
                </div>
                <div className="total-pill subtle">
                  <span className="total-pill-label">SKUs</span>
                  <strong className="mono">{mat.totalSkus.toLocaleString("es-CL")}</strong>
                </div>
              </div>
            </div>

            <div className="subgroup-grid">
              {mat.subgrupos.map((sub) => (
                <button
                  key={`${mat.material}-${sub.baseOptica}-${sub.tratamientos.join("+")}`}
                  type="button"
                  className="subgroup-card"
                  onClick={() =>
                    onSelectGroup({
                      material: mat.material,
                      baseOptica: sub.baseOptica,
                      tratamientos: sub.tratamientos,
                    })
                  }
                  title={`Abrir tabla Excel de ${sub.etiqueta}`}
                >
                  <div className="subgroup-card-top">
                    <span className="subgroup-title">{sub.etiqueta}</span>
                    <ArrowRight size={15} className="subgroup-arrow" />
                  </div>

                  <div className="subgroup-metrics">
                    <div>
                      <span className="metric-label">Unidades</span>
                      <div className="metric-val mono">{sub.unidades.toLocaleString("es-CL")}</div>
                    </div>
                    <div>
                      <span className="metric-label">Costo subtotal</span>
                      <div className="metric-val mono">{formatClp(sub.valorizacionCostoClp)}</div>
                    </div>
                    <div>
                      <span className="metric-label">SKUs</span>
                      <div className="metric-sub mono">{sub.skus}</div>
                    </div>
                  </div>
                </button>
              ))}
            </div>
          </article>
        ))}
      </div>
    </section>
  );
}
