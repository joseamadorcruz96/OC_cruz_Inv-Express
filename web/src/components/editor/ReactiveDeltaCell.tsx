import { memo } from "react";
import { Minus, Plus } from "lucide-react";

interface ReactiveDeltaCellProps {
  rowKey: string;
  stockActual: number;
  deltaStock: number;
  isEditing: boolean;
  onAdjust: (rowKey: string, step: number, stockActual: number) => void;
}

/**
 * Controles reactivos de +/- y columna de delta acumulado (+1, +2, -1...) al extremo derecho.
 * Memoizado para mantener 60 FPS en tablas con cientos de filas.
 */
export const ReactiveDeltaCell = memo(function ReactiveDeltaCell({
  rowKey,
  stockActual,
  deltaStock,
  isEditing,
  onAdjust,
}: ReactiveDeltaCellProps) {
  const projected = stockActual + deltaStock;
  const canSubtract = isEditing && projected > 0;

  return (
    <>
      <td className="excel-actions-cell">
        <div className="excel-step-group">
          <button
            type="button"
            className="excel-step-btn minus"
            disabled={!canSubtract}
            onClick={() => onAdjust(rowKey, -1, stockActual)}
            aria-label="Quitar 1 unidad"
            title="Quitar 1 unidad (-1)"
          >
            <Minus size={14} />
          </button>
          <button
            type="button"
            className="excel-step-btn plus"
            disabled={!isEditing}
            onClick={() => onAdjust(rowKey, +1, stockActual)}
            aria-label="Agregar 1 unidad"
            title="Agregar 1 unidad (+1)"
          >
            <Plus size={14} />
          </button>
        </div>
      </td>

      <td className="excel-delta-cell">
        {deltaStock !== 0 ? (
          <div className="delta-live-wrap">
            <span className={`delta-live-badge mono ${deltaStock > 0 ? "pos" : "neg"}`}>
              {deltaStock > 0 ? `+${deltaStock}` : deltaStock}
            </span>
            <span className="delta-projected mono" title="Stock resultante al finalizar">
              → {projected}
            </span>
          </div>
        ) : (
          <span className="delta-empty">—</span>
        )}
      </td>
    </>
  );
});
