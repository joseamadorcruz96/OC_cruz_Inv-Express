import { useEffect, useState, type FormEvent } from "react";
import { AlertCircle, Save, Trash2, X } from "lucide-react";
import { ApiClientError } from "../api/client";
import type { ArmazonDTO, ArmazonRequest } from "../types/api";

export interface ArmazonDraft {
  marca?: string;
  codigoModelo?: string;
  variante?: string;
  precio?: number | null;
  stock?: number;
  proveedor?: string | null;
}

interface ArmazonModalProps {
  armazon: ArmazonDTO | null;
  initialDraft?: ArmazonDraft | null;
  onClose: () => void;
  onSave: (payload: ArmazonRequest, existingId: number | null) => Promise<void>;
  onDelete?: (id: number) => Promise<void>;
}

export function ArmazonModal({
  armazon,
  initialDraft,
  onClose,
  onSave,
  onDelete,
}: ArmazonModalProps) {
  const isEditing = Boolean(armazon);

  const [marca, setMarca] = useState(armazon?.marca ?? initialDraft?.marca ?? "");
  const [codigoModelo, setCodigoModelo] = useState(
    armazon?.codigoModelo ?? initialDraft?.codigoModelo ?? ""
  );
  const [variante, setVariante] = useState(armazon?.variante ?? initialDraft?.variante ?? "");
  const [precio, setPrecio] = useState(
    armazon ? String(armazon.precio) : initialDraft?.precio != null ? String(initialDraft.precio) : ""
  );
  const [stock, setStock] = useState(
    armazon ? String(armazon.stock) : String(initialDraft?.stock ?? 1)
  );
  const [proveedor, setProveedor] = useState(
    armazon?.proveedor ?? initialDraft?.proveedor ?? ""
  );

  const [saving, setSaving] = useState(false);
  const [confirmArchive, setConfirmArchive] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [onClose]);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const precioNum = Number(precio);
    const stockNum = Number(stock);

    if (!marca.trim() || !codigoModelo.trim()) {
      setError("Marca y código de modelo son obligatorios.");
      return;
    }
    if (!Number.isInteger(precioNum) || precioNum < 0) {
      setError("Ingresa un precio entero en CLP válido (0 o mayor).");
      return;
    }
    if (!Number.isInteger(stockNum) || stockNum < 0) {
      setError("Ingresa un stock entero válido (0 o mayor).");
      return;
    }

    setError(null);
    setSaving(true);
    try {
      await onSave(
        {
          marca: marca.trim(),
          codigoModelo: codigoModelo.trim(),
          variante: variante.trim(),
          precio: precioNum,
          stock: stockNum,
          proveedor: proveedor.trim() ? proveedor.trim() : null,
          version: armazon?.version,
        },
        armazon ? armazon.id : null
      );
      onClose();
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError("No se pudo guardar el armazón.");
      }
    } finally {
      setSaving(false);
    }
  }

  async function handleArchive() {
    if (!armazon || !onDelete) return;
    setSaving(true);
    setError(null);
    try {
      await onDelete(armazon.id);
      onClose();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : "No se pudo archivar el armazón.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <div
      className="modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-labelledby="armazon-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="modal-card">
        <div className="modal-header">
          <h2 id="armazon-modal-title">{isEditing ? "Editar armazón" : "Nuevo armazón"}</h2>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Cerrar">
            <X size={16} />
          </button>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <AlertCircle size={18} style={{ flexShrink: 0 }} />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div className="form-grid-2">
            <div className="field">
              <label htmlFor="f-marca">Marca *</label>
              <input
                id="f-marca"
                className="input"
                required
                maxLength={80}
                autoFocus
                placeholder="Ej. Solis"
                value={marca}
                onChange={(e) => setMarca(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="f-codigo">Código modelo *</label>
              <input
                id="f-codigo"
                className="input mono"
                required
                maxLength={80}
                placeholder="Ej. SL-3025"
                value={codigoModelo}
                onChange={(e) => setCodigoModelo(e.target.value)}
              />
            </div>
          </div>

          <div className="field">
            <label htmlFor="f-variante">Variante (color, calibre, detalle)</label>
            <input
              id="f-variante"
              className="input"
              maxLength={120}
              placeholder="Ej. Negro Mate 54mm"
              value={variante}
              onChange={(e) => setVariante(e.target.value)}
            />
          </div>

          <div className="form-grid-2">
            <div className="field">
              <label htmlFor="f-precio">Precio CLP *</label>
              <input
                id="f-precio"
                className="input mono"
                type="number"
                min={0}
                step={1}
                required
                placeholder="49990"
                value={precio}
                onChange={(e) => setPrecio(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="f-stock">Stock actual *</label>
              <input
                id="f-stock"
                className="input mono"
                type="number"
                min={0}
                step={1}
                required
                value={stock}
                onChange={(e) => setStock(e.target.value)}
              />
            </div>
          </div>

          <div className="field">
            <label htmlFor="f-proveedor">Proveedor (opcional)</label>
            <input
              id="f-proveedor"
              className="input"
              maxLength={80}
              placeholder="Ej. Proveedor Norte"
              value={proveedor}
              onChange={(e) => setProveedor(e.target.value)}
            />
          </div>

          <div className="modal-footer">
            {isEditing && onDelete ? (
              confirmArchive ? (
                <div style={{ display: "flex", gap: 8, alignItems: "center" }}>
                  <button
                    type="button"
                    className="btn btn-danger-ghost btn-sm"
                    disabled={saving}
                    onClick={handleArchive}
                  >
                    Confirmar archivar
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => setConfirmArchive(false)}
                  >
                    Cancelar
                  </button>
                </div>
              ) : (
                <button
                  type="button"
                  className="btn btn-danger-ghost btn-sm"
                  onClick={() => setConfirmArchive(true)}
                >
                  <Trash2 size={15} />
                  <span>Archivar</span>
                </button>
              )
            ) : (
              <span />
            )}

            <div style={{ display: "flex", gap: 10 }}>
              <button type="button" className="btn btn-secondary" onClick={onClose}>
                Cancelar
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                <Save size={16} />
                <span>{saving ? "Guardando..." : isEditing ? "Guardar cambios" : "Crear armazón"}</span>
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
}
