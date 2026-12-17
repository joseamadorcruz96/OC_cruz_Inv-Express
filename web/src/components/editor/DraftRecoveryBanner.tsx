import { AlertTriangle, RotateCcw, Trash2 } from "lucide-react";
import { formatDateTimeCL } from "../../utils/format";

interface DraftRecoveryBannerProps {
  totalCambios: number;
  actualizadoEn: string;
  source: "backend" | "local";
  onRestore: () => void;
  onDiscard: () => void;
}

export function DraftRecoveryBanner({
  totalCambios,
  actualizadoEn,
  source,
  onRestore,
  onDiscard,
}: DraftRecoveryBannerProps) {
  return (
    <div className="draft-banner" role="alert">
      <div className="draft-banner-text">
        <AlertTriangle size={18} style={{ flexShrink: 0 }} />
        <div>
          <strong>Borrador preliminar detectado</strong> ({totalCambios} fila(s) con cambios sin
          finalizar · guardado el {formatDateTimeCL(actualizadoEn)}
          {source === "local" ? " · respaldo local" : ""}).
        </div>
      </div>

      <div className="draft-banner-actions">
        <button type="button" className="btn btn-primary btn-sm" onClick={onRestore}>
          <RotateCcw size={14} />
          <span>Restaurar borrador</span>
        </button>
        <button type="button" className="btn btn-secondary btn-sm" onClick={onDiscard}>
          <Trash2 size={14} />
          <span>Descartar</span>
        </button>
      </div>
    </div>
  );
}
