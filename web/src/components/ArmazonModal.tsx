import { useEffect, useState, type FormEvent } from "react";
import { AlertCircle, Save, Trash2, X } from "lucide-react";
import { ApiClientError } from "../api/client";
import type {
  ArmazonDTO,
  ArmazonRequest,
  MarcaDTO,
  MaterialArmazon,
  TipoArmazon,
  UbicacionArmazon,
} from "../types/api";
import { MarcaCombobox } from "./MarcaCombobox";

export interface ArmazonDraft {
  marcaId?: number | null;
  marca?: string;
  codigoModelo?: string;
  variante?: string;
  precio?: number | null;
  costo?: number | null;
  stock?: number;
  ubicacion?: UbicacionArmazon;
  proveedor?: string | null;
}

interface ArmazonModalProps {
  armazon: ArmazonDTO | null;
  initialDraft?: ArmazonDraft | null;
  marcas: MarcaDTO[];
  onMarcaCreated: (marca: MarcaDTO) => void;
  onClose: () => void;
  onSave: (payload: ArmazonRequest, existingId: number | null) => Promise<void>;
  onDelete?: (id: number) => Promise<void>;
}

export function ArmazonModal({
  armazon,
  initialDraft,
  marcas,
  onMarcaCreated,
  onClose,
  onSave,
  onDelete,
}: ArmazonModalProps) {
  const isEditing = Boolean(armazon);

  const initialMatchedMarca = (() => {
    if (armazon?.marcaId) return armazon.marcaId;
    if (initialDraft?.marcaId) return initialDraft.marcaId;
    if (initialDraft?.marca) {
      const m = marcas.find(
        (item) => item.nombre.toLowerCase() === initialDraft.marca?.trim().toLowerCase()
      );
      if (m) return m.id;
    }
    return null;
  })();

  const [marcaId, setMarcaId] = useState<number | null>(initialMatchedMarca);
  const [marcaNombre, setMarcaNombre] = useState(armazon?.marca ?? initialDraft?.marca ?? "");
  const [codigoModelo, setCodigoModelo] = useState(
    armazon?.codigoModelo ?? initialDraft?.codigoModelo ?? ""
  );
  const [variante, setVariante] = useState(armazon?.variante ?? initialDraft?.variante ?? "");
  const [precio, setPrecio] = useState(
    armazon ? String(armazon.precio) : initialDraft?.precio != null ? String(initialDraft.precio) : ""
  );
  const [costo, setCosto] = useState(
    armazon ? String(armazon.costo ?? 0) : initialDraft?.costo != null ? String(initialDraft.costo) : "0"
  );
  const [stock, setStock] = useState(
    armazon ? String(armazon.stock) : String(initialDraft?.stock ?? 1)
  );
  const [ubicacion, setUbicacion] = useState<UbicacionArmazon>(
    armazon?.ubicacion ?? initialDraft?.ubicacion ?? "SALA_VENTA"
  );
  const [tipoArmazon, setTipoArmazon] = useState<TipoArmazon>(armazon?.tipoArmazon ?? "OPTICO");
  const [materialArmazon, setMaterialArmazon] = useState<MaterialArmazon>(
    armazon?.materialArmazon ?? "NO_ESPECIFICADO"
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
    const costoNum = costo.trim() === "" ? 0 : Number(costo);
    const stockNum = Number(stock);

    if (marcaId == null) {
      setError("Selecciona una marca existente o créala al vuelo en el selector de marcas.");
      return;
    }
    if (!codigoModelo.trim()) {
      setError("El código de modelo es obligatorio.");
      return;
    }
    if (!Number.isInteger(precioNum) || precioNum < 0) {
      setError("Ingresa un precio entero en CLP válido (0 o mayor).");
      return;
    }
    if (!Number.isInteger(costoNum) || costoNum < 0) {
      setError("Ingresa un costo entero en CLP válido (0 o mayor).");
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
          marcaId,
          marca: marcaNombre.trim() || undefined,
          codigoModelo: codigoModelo.trim(),
          variante: variante.trim(),
          precio: precioNum,
          costo: costoNum,
          stock: stockNum,
          ubicacion,
          tipoArmazon,
          materialArmazon,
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
              <label htmlFor="f-marca">Marca controlada *</label>
              <MarcaCombobox
                id="f-marca"
                marcas={marcas}
                selectedMarcaId={marcaId}
                initialText={marcaNombre}
                ambito="ARMAZONES"
                required
                placeholder="Buscar o crear marca..."
                onSelect={(m) => {
                  setMarcaId(m ? m.id : null);
                  setMarcaNombre(m ? m.nombre : "");
                }}
                onMarcaCreated={onMarcaCreated}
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

          <div className="form-grid-2">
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

            <div className="field">
              <label htmlFor="f-ubicacion">Ubicación *</label>
              <select
                id="f-ubicacion"
                className="input"
                value={ubicacion}
                onChange={(e) => setUbicacion(e.target.value as UbicacionArmazon)}
              >
                <option value="SALA_VENTA">Sala de Venta</option>
                <option value="BODEGA">Bodega</option>
              </select>
            </div>
          </div>

          <div className="form-grid-3">
            <div className="field">
              <label htmlFor="f-precio">Precio venta CLP *</label>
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
              <label htmlFor="f-costo">Costo CLP</label>
              <input
                id="f-costo"
                className="input mono"
                type="number"
                min={0}
                step={1}
                placeholder="14500"
                value={costo}
                onChange={(e) => setCosto(e.target.value)}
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

          <div className="form-grid-2">
            <div className="field">
              <label htmlFor="f-tipo-arm">Tipo</label>
              <select
                id="f-tipo-arm"
                className="input"
                value={tipoArmazon}
                onChange={(e) => setTipoArmazon(e.target.value as TipoArmazon)}
              >
                <option value="OPTICO">Óptico</option>
                <option value="SOL">Sol</option>
              </select>
            </div>

            <div className="field">
              <label htmlFor="f-mat-arm">Material</label>
              <select
                id="f-mat-arm"
                className="input"
                value={materialArmazon}
                onChange={(e) => setMaterialArmazon(e.target.value as MaterialArmazon)}
              >
                <option value="NO_ESPECIFICADO">Sin especificar</option>
                <option value="ACETATO">Acetato</option>
                <option value="METALICO">Metálico</option>
                <option value="TITANIO">Titanio</option>
                <option value="TR90">TR90</option>
                <option value="MIXTO">Mixto</option>
              </select>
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
