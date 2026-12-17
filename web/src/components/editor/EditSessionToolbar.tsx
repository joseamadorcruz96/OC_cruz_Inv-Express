import { CheckCircle2, Clock, Lock, LockOpen, Save, X } from "lucide-react";
import type { BatchEditorSummary } from "../../hooks/useBatchEditor";

interface EditSessionToolbarProps {
  isEditing: boolean;
  hasChanges: boolean;
  summary: BatchEditorSummary;
  savingDraft: boolean;
  committing: boolean;
  lastDraftSavedAt: string | null;
  disabledEnable?: boolean;
  disabledEnableHint?: string;
  onEnableEditing: () => void;
  onSaveDraftNow: () => void;
  onFinalize: () => void;
  onCancel: () => void;
}

function formatTimeOnly(iso: string): string {
  try {
    return new Date(iso).toLocaleTimeString("es-CL", {
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
    });
  } catch {
    return "";
  }
}

export function EditSessionToolbar({
  isEditing,
  hasChanges,
  summary,
  savingDraft,
  committing,
  lastDraftSavedAt,
  disabledEnable = false,
  disabledEnableHint,
  onEnableEditing,
  onSaveDraftNow,
  onFinalize,
  onCancel,
}: EditSessionToolbarProps) {
  if (!isEditing) {
    return (
      <div className="edit-toolbar idle">
        <div className="edit-toolbar-info">
          <LockOpen size={16} className="toolbar-icon-muted" />
          <span>
            Modo lectura — Los filtros están libres. Activa la edición para modificar unidades en la
            tabla sin conflictos.
          </span>
        </div>

        <button
          type="button"
          className="btn btn-primary"
          disabled={disabledEnable}
          title={disabledEnable ? disabledEnableHint : "Bloquear filtros y habilitar edición de tabla"}
          onClick={onEnableEditing}
        >
          <Lock size={16} />
          <span>Habilitar edición</span>
        </button>
      </div>
    );
  }

  return (
    <div className="edit-toolbar active" role="region" aria-label="Barra de sesión de edición">
      <div className="edit-toolbar-left">
        <span className="edit-lock-pill">
          <Lock size={13} />
          <span>Edición activa · Filtros bloqueados</span>
        </span>

        <div className="edit-summary-pills">
          <span className="summary-chip">
            <strong>{summary.totalFilas}</strong> fila(s) con cambios
          </span>
          {summary.unidadesSumadas > 0 && (
            <span className="summary-chip pos mono">+{summary.unidadesSumadas}</span>
          )}
          {summary.unidadesRestadas > 0 && (
            <span className="summary-chip neg mono">-{summary.unidadesRestadas}</span>
          )}
        </div>

        <span className="autosave-hint">
          <Clock size={13} />
          {savingDraft
            ? "Guardando borrador..."
            : lastDraftSavedAt
              ? `Borrador guardado ${formatTimeOnly(lastDraftSavedAt)}`
              : "Autoguardado de emergencia cada 15s"}
        </span>
      </div>

      <div className="edit-toolbar-actions">
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={!hasChanges || savingDraft || committing}
          onClick={onSaveDraftNow}
          title="Guardar borrador preliminar ahora"
        >
          <Save size={15} />
          <span>Guardar borrador preliminar</span>
        </button>

        <button
          type="button"
          className="btn btn-danger-ghost btn-sm"
          disabled={committing}
          onClick={onCancel}
        >
          <X size={15} />
          <span>Cancelar</span>
        </button>

        <button
          type="button"
          className="btn btn-primary btn-sm"
          disabled={!hasChanges || committing}
          onClick={onFinalize}
        >
          <CheckCircle2 size={15} />
          <span>{committing ? "Aplicando cambios..." : "Finalizar edición"}</span>
        </button>
      </div>
    </div>
  );
}
