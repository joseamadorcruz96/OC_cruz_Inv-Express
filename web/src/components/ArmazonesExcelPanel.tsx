import { memo, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Pencil, RefreshCw, Search, X } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import { useBatchEditor, type PendingRowChange } from "../hooks/useBatchEditor";
import { orchestrateArmazonesCommit } from "../services/batchOrchestrator";
import type {
  ArmazonDTO,
  MarcaDTO,
  MaterialArmazon,
  TipoArmazon,
  UbicacionArmazon,
} from "../types/api";
import { formatClp } from "../utils/format";
import { DraftRecoveryBanner } from "./editor/DraftRecoveryBanner";
import { EditSessionToolbar } from "./editor/EditSessionToolbar";
import { ReactiveDeltaCell } from "./editor/ReactiveDeltaCell";

export const TIPO_ARMAZON_OPTIONS: { value: TipoArmazon; label: string }[] = [
  { value: "OPTICO", label: "Óptico" },
  { value: "SOL", label: "Sol" },
];

export const MATERIAL_ARMAZON_OPTIONS: { value: MaterialArmazon; label: string }[] = [
  { value: "ACETATO", label: "Acetato" },
  { value: "METALICO", label: "Metálico" },
  { value: "TITANIO", label: "Titanio" },
  { value: "TR90", label: "TR90" },
  { value: "MIXTO", label: "Mixto" },
  { value: "NO_ESPECIFICADO", label: "Sin especificar" },
];

const MATERIAL_ARMAZON_LABELS: Record<MaterialArmazon, string> = {
  ACETATO: "Acetato",
  METALICO: "Metálico",
  TITANIO: "Titanio",
  TR90: "TR90",
  MIXTO: "Mixto",
  NO_ESPECIFICADO: "—",
};

interface ArmazonExcelRowProps {
  armazon: ArmazonDTO;
  change: PendingRowChange | undefined;
  isEditing: boolean;
  onAdjust: (rowKey: string, step: number, stockActual: number) => void;
  onPriceChange: (rowKey: string, original: number | null, next: number | null) => void;
  onEditModal: (armazon: ArmazonDTO) => void;
}

const ArmazonExcelRow = memo(function ArmazonExcelRow({
  armazon,
  change,
  isEditing,
  onAdjust,
  onPriceChange,
  onEditModal,
}: ArmazonExcelRowProps) {
  const rowKey = String(armazon.id);
  const deltaStock = change?.deltaStock ?? 0;
  const priceDisplay =
    change?.nuevoPrecio !== undefined && change.nuevoPrecio !== null
      ? change.nuevoPrecio
      : armazon.precio;
  const isModified =
    deltaStock !== 0 || change?.nuevoPrecio !== undefined || change?.nuevoCosto !== undefined;

  return (
    <tr
      className={`excel-row ${armazon.stock === 0 && !isModified ? "row-zero" : ""} ${
        isModified ? "row-modified" : ""
      }`}
    >
      <td className="excel-priority mono">
        <div className="armazon-cell-model">
          <span>{armazon.codigoModelo}</span>
          {!isEditing && (
            <button
              type="button"
              className="row-mini-edit"
              onClick={() => onEditModal(armazon)}
              title="Editar ficha completa"
            >
              <Pencil size={12} />
            </button>
          )}
        </div>
      </td>
      <td>{armazon.variante || <span className="muted-dash">—</span>}</td>
      <td>
        <span className="type-badge">
          {armazon.tipoArmazon === "SOL" ? "Sol" : "Óptico"}
        </span>{" "}
        <span className="muted-small">{MATERIAL_ARMAZON_LABELS[armazon.materialArmazon]}</span>
      </td>
      <td>
        <span className={`loc-badge ${armazon.ubicacion === "BODEGA" ? "bodega" : "sala"}`}>
          {armazon.ubicacion === "BODEGA" ? "Bodega" : "Sala"}
        </span>
      </td>
      <td className="excel-priority num mono">
        <span
          className={`stock-cell-val ${
            armazon.stock === 0 ? "zero" : armazon.stock <= 1 ? "low" : "ok"
          }`}
        >
          {armazon.stock}
        </span>
      </td>
      <td className="excel-priority num mono">
        {isEditing ? (
          <input
            type="number"
            min={0}
            step={100}
            className="excel-inline-input mono"
            value={priceDisplay}
            onChange={(e) => {
              const n = Number(e.target.value);
              if (!Number.isNaN(n) && n >= 0) {
                onPriceChange(rowKey, armazon.precio, Math.round(n));
              }
            }}
          />
        ) : (
          formatClp(priceDisplay)
        )}
      </td>
      <td className="num mono excel-cost-col">
        {armazon.costo > 0 ? formatClp(armazon.costo) : <span className="muted-dash">—</span>}
      </td>

      <ReactiveDeltaCell
        rowKey={rowKey}
        stockActual={armazon.stock}
        deltaStock={deltaStock}
        isEditing={isEditing}
        onAdjust={onAdjust}
      />
    </tr>
  );
});

interface ArmazonesExcelPanelProps {
  marcas: MarcaDTO[];
  initialMarcaId: number | null;
  reloadToken: number;
  onEditArmazon: (armazon: ArmazonDTO) => void;
  onBatchCommitted: () => void;
  onToast: (message: string, isError?: boolean) => void;
}

export function ArmazonesExcelPanel({
  marcas,
  initialMarcaId,
  reloadToken,
  onEditArmazon,
  onBatchCommitted,
  onToast,
}: ArmazonesExcelPanelProps) {
  // Filtros: Marca (1 elección), Tipo (múltiple), Material (múltiple), Ubicación, Ocultar stock 0
  const [marcaId, setMarcaId] = useState<number | null>(initialMarcaId);
  const [tipos, setTipos] = useState<TipoArmazon[]>([]);
  const [materiales, setMateriales] = useState<MaterialArmazon[]>([]);
  const [ubicacion, setUbicacion] = useState<UbicacionArmazon | "">("");
  const [query, setQuery] = useState("");
  const [ocultarStockCero, setOcultarStockCero] = useState(false);

  const [items, setItems] = useState<ArmazonDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [committing, setCommitting] = useState(false);

  const reqSeq = useRef(0);

  useEffect(() => {
    if (initialMarcaId != null) {
      setMarcaId(initialMarcaId);
    } else if (marcaId == null && marcas.length > 0) {
      setMarcaId(marcas[0].id);
    }
  }, [initialMarcaId, marcas, marcaId]);

  const currentFilters = useMemo(
    () => ({
      marcaId,
      tipos,
      materiales,
      ubicacion,
      query,
      ocultarStockCero,
    }),
    [marcaId, tipos, materiales, ubicacion, query, ocultarStockCero]
  );

  const editor = useBatchEditor({
    ambito: "ARMAZONES",
    currentFilters,
    autosaveIntervalMs: 15_000,
    onDraftError: (msg) => onToast(msg, true),
  });

  const loadArmazones = useCallback(async () => {
    const seq = ++reqSeq.current;
    setLoading(true);
    setError(null);
    try {
      const data = await api.buscarArmazones(query, marcaId != null ? 500 : 120, {
        marcaId,
        ubicacion,
        tipos,
        materiales,
      });
      if (seq === reqSeq.current) {
        setItems(data);
      }
    } catch (err) {
      if (seq === reqSeq.current) {
        setError(err instanceof ApiClientError ? err.message : "Error cargando armazones.");
      }
    } finally {
      if (seq === reqSeq.current) {
        setLoading(false);
      }
    }
  }, [query, marcaId, ubicacion, tipos, materiales]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadArmazones();
    }, query ? 180 : 0);
    return () => window.clearTimeout(timer);
  }, [loadArmazones, query, reloadToken]);

  const visibleItems = useMemo(() => {
    if (!ocultarStockCero) return items;
    return items.filter((a) => a.stock > 0 || editor.pendingRowKeys.has(String(a.id)));
  }, [items, ocultarStockCero, editor.pendingRowKeys]);

  function toggleTipo(t: TipoArmazon) {
    setTipos((prev) => (prev.includes(t) ? prev.filter((x) => x !== t) : [...prev, t]));
  }

  function toggleMaterial(m: MaterialArmazon) {
    setMateriales((prev) => (prev.includes(m) ? prev.filter((x) => x !== m) : [...prev, m]));
  }

  async function handleFinalize() {
    setCommitting(true);
    setError(null);
    try {
      const result = await orchestrateArmazonesCommit(
        items,
        editor.pendingChanges,
        currentFilters
      );
      editor.clearAfterCommit();
      onToast(
        `Lote #${result.lote.id} aplicado: ${result.lote.totalItemsModificados} armazón(es) actualizados (delta neto ${
          result.lote.deltaNeto >= 0 ? `+${result.lote.deltaNeto}` : result.lote.deltaNeto
        }).`
      );
      await loadArmazones();
      onBatchCommitted();
    } catch (err) {
      const msg =
        err instanceof ApiClientError
          ? err.message
          : err instanceof Error
            ? err.message
            : "No se pudo aplicar el lote de armazones.";
      setError(msg);
      onToast(msg, true);
    } finally {
      setCommitting(false);
    }
  }

  function handleRestoreDraft() {
    const filtros = editor.acceptRecoveredDraft();
    if (!filtros) return;
    if (typeof filtros.marcaId === "number") setMarcaId(filtros.marcaId);
    if (Array.isArray(filtros.tipos)) setTipos(filtros.tipos as TipoArmazon[]);
    if (Array.isArray(filtros.materiales)) setMateriales(filtros.materiales as MaterialArmazon[]);
    if (typeof filtros.ubicacion === "string") setUbicacion(filtros.ubicacion as UbicacionArmazon | "");
    if (typeof filtros.query === "string") setQuery(filtros.query);
    if (typeof filtros.ocultarStockCero === "boolean") setOcultarStockCero(filtros.ocultarStockCero);
    onToast("Borrador preliminar de armazones restaurado. Edición activa.");
  }

  const selectedBrandName =
    marcas.find((m) => m.id === marcaId)?.nombre ?? "Todas las marcas";

  return (
    <section className="excel-panel-shell">
      {editor.recoverableDraft && !editor.isEditing && (
        <DraftRecoveryBanner
          totalCambios={Object.keys(editor.recoverableDraft.cambios).length}
          actualizadoEn={editor.recoverableDraft.actualizadoEn}
          source={editor.recoverableDraft.source}
          onRestore={handleRestoreDraft}
          onDiscard={() => void editor.discardRecoveredDraft()}
        />
      )}

      {/* Filtros bloqueables en modo edición */}
      <fieldset
        className={`excel-filters-card ${editor.isEditing ? "locked" : ""}`}
        disabled={editor.isEditing}
      >
        <div className="excel-filters-grid">
          {/* 1. Marca (1 sola elección) */}
          <div className="filter-block">
            <label htmlFor="arm-excel-marca" className="filter-block-label">
              Marca (1 elección)
            </label>
            <select
              id="arm-excel-marca"
              className="input filter-select-compact"
              value={marcaId ?? ""}
              onChange={(e) => setMarcaId(e.target.value ? Number(e.target.value) : null)}
            >
              <option value="">Todas las marcas (top 120)</option>
              {marcas.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.nombre}
                </option>
              ))}
            </select>
          </div>

          {/* 2. Tipo Óptico / Sol (múltiple) */}
          <div className="filter-block">
            <span className="filter-block-label">Tipo (múltiple)</span>
            <div className="choice-row">
              {TIPO_ARMAZON_OPTIONS.map((opt) => {
                const active = tipos.includes(opt.value);
                return (
                  <label key={opt.value} className={`choice-pill multi ${active ? "active" : ""}`}>
                    <input
                      type="checkbox"
                      checked={active}
                      onChange={() => toggleTipo(opt.value)}
                    />
                    <span>{opt.label}</span>
                  </label>
                );
              })}
            </div>
          </div>

          {/* 3. Ubicación */}
          <div className="filter-block">
            <span className="filter-block-label">Ubicación</span>
            <div className="choice-row">
              {(["", "SALA_VENTA", "BODEGA"] as const).map((u) => (
                <label key={u || "all"} className={`choice-pill ${ubicacion === u ? "active" : ""}`}>
                  <input
                    type="radio"
                    name="arm-excel-ubicacion"
                    checked={ubicacion === u}
                    onChange={() => setUbicacion(u)}
                  />
                  <span>{u === "" ? "Todas" : u === "SALA_VENTA" ? "Sala" : "Bodega"}</span>
                </label>
              ))}
            </div>
          </div>
        </div>

        {/* 4. Material (múltiple: Acetato, Metálico, Titanio, TR90, Mixto) */}
        <div className="excel-filters-subrow split">
          <div className="filter-block">
            <span className="filter-block-label">Material (múltiple)</span>
            <div className="choice-row">
              {MATERIAL_ARMAZON_OPTIONS.map((opt) => {
                const active = materiales.includes(opt.value);
                return (
                  <label key={opt.value} className={`choice-pill multi ${active ? "active" : ""}`}>
                    <input
                      type="checkbox"
                      checked={active}
                      onChange={() => toggleMaterial(opt.value)}
                    />
                    <span>{opt.label}</span>
                  </label>
                );
              })}
            </div>
          </div>

          <div className="filter-block">
            <span className="filter-block-label">Búsqueda rápida y stock</span>
            <div className="choice-row">
              <div className="mini-search">
                <Search size={14} className="mini-search-icon" />
                <input
                  type="search"
                  className="input mini-search-input"
                  placeholder="Modelo o variante..."
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                />
                {query && (
                  <button
                    type="button"
                    className="mini-search-clear"
                    onClick={() => setQuery("")}
                    aria-label="Limpiar"
                  >
                    <X size={13} />
                  </button>
                )}
              </div>

              <label className="checkbox-inline">
                <input
                  type="checkbox"
                  checked={ocultarStockCero}
                  onChange={(e) => setOcultarStockCero(e.target.checked)}
                />
                <span>Ocultar stock 0</span>
              </label>
            </div>
          </div>
        </div>
      </fieldset>

      {/* Barra de sesión de edición (idéntico motor desacoplado) */}
      <EditSessionToolbar
        isEditing={editor.isEditing}
        hasChanges={editor.hasChanges}
        summary={editor.summary}
        savingDraft={editor.savingDraft}
        committing={committing}
        lastDraftSavedAt={editor.lastDraftSavedAt}
        disabledEnable={visibleItems.length === 0}
        disabledEnableHint="No hay armazones visibles para editar"
        onEnableEditing={editor.enableEditing}
        onSaveDraftNow={() => void editor.saveDraftNow()}
        onFinalize={() => void handleFinalize()}
        onCancel={() => void editor.cancelEditing()}
      />

      <div className="excel-meta-bar">
        <span>
          {loading
            ? "Cargando armazones..."
            : `${visibleItems.length.toLocaleString("es-CL")} armazón(es) en tabla · ${selectedBrandName}`}
        </span>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={editor.isEditing}
          onClick={() => void loadArmazones()}
          title="Recargar tabla"
        >
          <RefreshCw size={14} />
        </button>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          <span>{error}</span>
        </div>
      )}

      <section className="table-card excel-table-card">
        <div className="excel-table-scroll">
          <table className="excel-table">
            <thead>
              <tr>
                <th className="col-priority">Código Modelo</th>
                <th>Variante / Color</th>
                <th>Tipo · Material</th>
                <th>Ubicación</th>
                <th className="col-priority num">Stock</th>
                <th className="col-priority num">Precio Unitario</th>
                <th className="num">Costo</th>
                <th className="center">Ajustar</th>
                <th className="num">Cambio</th>
              </tr>
            </thead>
            <tbody>
              {visibleItems.map((arm) => (
                <ArmazonExcelRow
                  key={arm.id}
                  armazon={arm}
                  change={editor.pendingChanges[String(arm.id)]}
                  isEditing={editor.isEditing}
                  onAdjust={editor.applyDelta}
                  onPriceChange={editor.setPriceOverride}
                  onEditModal={onEditArmazon}
                />
              ))}
              {!loading && visibleItems.length === 0 && (
                <tr>
                  <td colSpan={9} style={{ textAlign: "center", padding: 32, color: "var(--ink-600)" }}>
                    Sin armazones para los filtros seleccionados.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </section>
  );
}
