import { useEffect, useState, type FormEvent } from "react";
import { AlertCircle, Save, Trash2, X } from "lucide-react";
import { ApiClientError } from "../api/client";
import type {
  BaseOptica,
  CristalDTO,
  CristalRequest,
  MarcaDTO,
  MaterialCristal,
  TratamientoCristal,
} from "../types/api";
import { MarcaCombobox } from "./MarcaCombobox";

export const TRATAMIENTO_OPTIONS: { value: TratamientoCristal; label: string }[] = [
  { value: "AR", label: "AR" },
  { value: "FILTRO_AZUL", label: "Filtro Azul" },
  { value: "POLARIZADO", label: "Polarizado" },
  { value: "UV", label: "UV" },
  { value: "HIDROFOBICO", label: "Hidrofóbico" },
  { value: "ESPEJADO", label: "Espejado" },
];

export const MATERIAL_LABELS: Record<MaterialCristal, string> = {
  ORGANICO: "Orgánico",
  MINERAL: "Mineral",
  POLICARBONATO: "Policarbonato",
  TRIVEX: "Trivex",
};

export const BASE_LABELS: Record<BaseOptica, string> = {
  BLANCO: "Blanco",
  FOTO_GRIS: "Foto Gris",
  FOTO_CAFE: "Foto Café",
  SOLAR: "Solar",
};

export interface CristalPreset {
  material?: MaterialCristal;
  baseOptica?: BaseOptica;
  tratamientos?: TratamientoCristal[];
  indice?: string;
  nombreProducto?: string;
}

interface CristalModalProps {
  cristal: CristalDTO | null;
  initialPreset?: CristalPreset | null;
  marcas: MarcaDTO[];
  onMarcaCreated: (marca: MarcaDTO) => void;
  onClose: () => void;
  onSave: (payload: CristalRequest, existingId: number | null) => Promise<void>;
  onDelete?: (id: number) => Promise<void>;
}

function isQuarterStep(n: number): boolean {
  return Math.round(Math.abs(n) * 100) % 25 === 0;
}

export function CristalModal({
  cristal,
  initialPreset,
  marcas,
  onMarcaCreated,
  onClose,
  onSave,
  onDelete,
}: CristalModalProps) {
  const isEditing = Boolean(cristal);

  const [marcaId, setMarcaId] = useState<number | null>(cristal?.marcaId ?? null);
  const [material, setMaterial] = useState<MaterialCristal>(
    cristal?.material ?? initialPreset?.material ?? "ORGANICO"
  );
  const [indice, setIndice] = useState(
    cristal?.indice != null ? String(cristal.indice) : (initialPreset?.indice ?? "1.56")
  );
  const [baseOptica, setBaseOptica] = useState<BaseOptica>(
    cristal?.baseOptica ?? initialPreset?.baseOptica ?? "BLANCO"
  );
  const [tratamientos, setTratamientos] = useState<TratamientoCristal[]>(
    cristal?.tratamientos ?? initialPreset?.tratamientos ?? []
  );
  const [esfera, setEsfera] = useState(cristal ? cristal.esfera.toFixed(2) : "0.00");
  const [cilindro, setCilindro] = useState(cristal ? cristal.cilindro.toFixed(2) : "0.00");
  const [diametro, setDiametro] = useState(cristal?.diametro != null ? String(cristal.diametro) : "70");
  const [nombreProducto, setNombreProducto] = useState(
    cristal?.nombreProducto ?? initialPreset?.nombreProducto ?? ""
  );
  const [costo, setCosto] = useState(cristal ? String(cristal.costo) : "0");
  const [precioVenta, setPrecioVenta] = useState(
    cristal?.precioVenta != null ? String(cristal.precioVenta) : ""
  );
  const [stock, setStock] = useState(cristal ? String(cristal.stock) : "2");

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

  function toggleTratamiento(t: TratamientoCristal) {
    setTratamientos((prev) =>
      prev.includes(t) ? prev.filter((x) => x !== t) : [...prev, t]
    );
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const esfNum = Number(esfera);
    const cilNum = cilindro.trim() === "" ? 0 : Number(cilindro);
    const indNum = indice.trim() === "" ? null : Number(indice);
    const diamNum = diametro.trim() === "" ? null : Number(diametro);
    const costoNum = costo.trim() === "" ? 0 : Number(costo);
    const pVentaNum = precioVenta.trim() === "" ? null : Number(precioVenta);
    const stockNum = Number(stock);

    if (Number.isNaN(esfNum) || esfNum < -20 || esfNum > 20 || !isQuarterStep(esfNum)) {
      setError("La esfera debe estar entre -20.00 y +20.00 en pasos de 0.25.");
      return;
    }
    if (Number.isNaN(cilNum) || cilNum < -10 || cilNum > 10 || !isQuarterStep(cilNum)) {
      setError("El cilindro debe estar entre -10.00 y +10.00 en pasos de 0.25.");
      return;
    }
    if (indNum !== null && (Number.isNaN(indNum) || indNum < 1.45 || indNum > 1.95)) {
      setError("El índice de refracción debe estar entre 1.45 y 1.95.");
      return;
    }
    if (diamNum !== null && (!Number.isInteger(diamNum) || diamNum < 50 || diamNum > 85)) {
      setError("El diámetro debe ser un entero entre 50 y 85 mm.");
      return;
    }
    if (!Number.isInteger(costoNum) || costoNum < 0) {
      setError("Ingresa un costo entero válido (0 o mayor).");
      return;
    }
    if (pVentaNum !== null && (!Number.isInteger(pVentaNum) || pVentaNum < 0)) {
      setError("Ingresa un precio de venta entero válido (0 o mayor).");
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
          material,
          indice: indNum,
          baseOptica,
          tratamientos,
          esfera: esfNum,
          cilindro: cilNum,
          diametro: diamNum,
          nombreProducto: nombreProducto.trim(),
          costo: costoNum,
          precioVenta: pVentaNum,
          stock: stockNum,
          version: cristal?.version,
        },
        cristal ? cristal.id : null
      );
      onClose();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : "No se pudo guardar el cristal.");
    } finally {
      setSaving(false);
    }
  }

  async function handleArchive() {
    if (!cristal || !onDelete) return;
    setSaving(true);
    setError(null);
    try {
      await onDelete(cristal.id);
      onClose();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : "No se pudo archivar el cristal.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <div
      className="modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-labelledby="cristal-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="modal-card modal-card-lg">
        <div className="modal-header">
          <h2 id="cristal-modal-title">{isEditing ? "Editar cristal" : "Nuevo cristal"}</h2>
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
          <div className="form-grid-3">
            <div className="field">
              <label htmlFor="c-esf">Esfera (ESF) *</label>
              <input
                id="c-esf"
                className="input mono"
                type="number"
                step="0.25"
                min="-20"
                max="20"
                required
                value={esfera}
                onChange={(e) => setEsfera(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="c-cil">Cilindro (CIL) *</label>
              <input
                id="c-cil"
                className="input mono"
                type="number"
                step="0.25"
                min="-10"
                max="10"
                required
                value={cilindro}
                onChange={(e) => setCilindro(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="c-diam">Diámetro (mm)</label>
              <input
                id="c-diam"
                className="input mono"
                type="number"
                min={50}
                max={85}
                step={1}
                placeholder="70"
                value={diametro}
                onChange={(e) => setDiametro(e.target.value)}
              />
            </div>
          </div>

          <div className="form-grid-3">
            <div className="field">
              <label htmlFor="c-mat">Material *</label>
              <select
                id="c-mat"
                className="input"
                value={material}
                onChange={(e) => setMaterial(e.target.value as MaterialCristal)}
              >
                <option value="ORGANICO">Orgánico</option>
                <option value="MINERAL">Mineral</option>
                <option value="POLICARBONATO">Policarbonato</option>
                <option value="TRIVEX">Trivex</option>
              </select>
            </div>

            <div className="field">
              <label htmlFor="c-ind">Índice refracción</label>
              <input
                id="c-ind"
                className="input mono"
                type="number"
                step="0.01"
                min="1.45"
                max="1.95"
                placeholder="1.56"
                value={indice}
                onChange={(e) => setIndice(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="c-base">Base óptica *</label>
              <select
                id="c-base"
                className="input"
                value={baseOptica}
                onChange={(e) => setBaseOptica(e.target.value as BaseOptica)}
              >
                <option value="BLANCO">Blanco</option>
                <option value="FOTO_GRIS">Foto Gris</option>
                <option value="FOTO_CAFE">Foto Café</option>
                <option value="SOLAR">Solar</option>
              </select>
            </div>
          </div>

          <div className="field">
            <label>Tratamientos combinables</label>
            <div className="chip-group">
              {TRATAMIENTO_OPTIONS.map((opt) => {
                const active = tratamientos.includes(opt.value);
                return (
                  <button
                    key={opt.value}
                    type="button"
                    className={`trat-chip ${active ? "active" : ""}`}
                    onClick={() => toggleTratamiento(opt.value)}
                  >
                    {opt.label}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="form-grid-2">
            <div className="field">
              <label htmlFor="c-marca">Marca / Laboratorio (opcional)</label>
              <MarcaCombobox
                id="c-marca"
                marcas={marcas}
                selectedMarcaId={marcaId}
                initialText={cristal?.marcaNombre ?? ""}
                ambito="CRISTALES"
                placeholder="Sin marca específica..."
                onSelect={(m) => setMarcaId(m ? m.id : null)}
                onMarcaCreated={onMarcaCreated}
              />
            </div>

            <div className="field">
              <label htmlFor="c-nombre">Línea / Nombre producto (opcional)</label>
              <input
                id="c-nombre"
                className="input"
                maxLength={80}
                placeholder="Ej. BlueShield 1.61"
                value={nombreProducto}
                onChange={(e) => setNombreProducto(e.target.value)}
              />
            </div>
          </div>

          <div className="form-grid-3">
            <div className="field">
              <label htmlFor="c-costo">Costo CLP *</label>
              <input
                id="c-costo"
                className="input mono"
                type="number"
                min={0}
                step={1}
                required
                value={costo}
                onChange={(e) => setCosto(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="c-pventa">Precio venta ref. CLP</label>
              <input
                id="c-pventa"
                className="input mono"
                type="number"
                min={0}
                step={1}
                placeholder="Opcional"
                value={precioVenta}
                onChange={(e) => setPrecioVenta(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="c-stock">Stock (unidades) *</label>
              <input
                id="c-stock"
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
                <span>{saving ? "Guardando..." : isEditing ? "Guardar cambios" : "Crear cristal"}</span>
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
}
