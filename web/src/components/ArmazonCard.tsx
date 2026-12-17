import { Minus, Pencil, Plus } from "lucide-react";
import type { ArmazonDTO } from "../types/api";
import { formatClp } from "../utils/format";

interface ArmazonCardProps {
  armazon: ArmazonDTO;
  busy: boolean;
  onAdjustStock: (armazon: ArmazonDTO, delta: number) => void;
  onEdit: (armazon: ArmazonDTO) => void;
}

export function ArmazonCard({ armazon, busy, onAdjustStock, onEdit }: ArmazonCardProps) {
  const stockLevel = armazon.stock === 0 ? "zero" : armazon.stock <= 1 ? "low" : "ok";
  const stockLabel =
    stockLevel === "zero" ? "Sin stock" : stockLevel === "low" ? "Stock bajo" : "Disponible";
  const isBodega = armazon.ubicacion === "BODEGA";

  return (
    <article className="armazon-card">
      <div className="armazon-card-top">
        <div>
          <div className="badge-row">
            <span className="brand-badge">{armazon.marca}</span>
            <span className={`loc-badge ${isBodega ? "bodega" : "sala"}`}>
              {isBodega ? "Bodega" : "Sala"}
            </span>
          </div>
          <h3 className="armazon-model mono">{armazon.codigoModelo}</h3>
          {armazon.variante && <p className="armazon-variant">{armazon.variante}</p>}
          {armazon.proveedor && <p className="armazon-provider">Prov: {armazon.proveedor}</p>}
        </div>

        <div className="price-block">
          <div className="price-value mono">{formatClp(armazon.precio)}</div>
          {armazon.costo > 0 && (
            <div className="cost-sub mono">Costo: {formatClp(armazon.costo)}</div>
          )}
          <span className={`stock-badge ${stockLevel}`}>{stockLabel}</span>
        </div>
      </div>

      <div className="armazon-card-footer">
        <div className="stepper" aria-label={`Ajustar stock de ${armazon.marca} ${armazon.codigoModelo}`}>
          <button
            type="button"
            className="btn-step minus"
            disabled={busy || armazon.stock <= 0}
            onClick={() => onAdjustStock(armazon, -1)}
            aria-label="Restar 1 unidad"
            title="Restar 1 unidad"
          >
            <Minus size={20} />
          </button>

          <span className="stepper-count mono" aria-live="polite">
            {armazon.stock}
          </span>

          <button
            type="button"
            className="btn-step plus"
            disabled={busy}
            onClick={() => onAdjustStock(armazon, +1)}
            aria-label="Sumar 1 unidad"
            title="Sumar 1 unidad"
          >
            <Plus size={20} />
          </button>
        </div>

        <button type="button" className="btn-icon-edit" onClick={() => onEdit(armazon)}>
          <Pencil size={15} />
          <span>Editar</span>
        </button>
      </div>
    </article>
  );
}
