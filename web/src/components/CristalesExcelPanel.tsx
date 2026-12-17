import { memo, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Info, Plus, RefreshCw } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import {
  buildDiopterGridRows,
  CYLINDER_STEPS,
  formatDiopter,
  isMineralHighLiteSelection,
  type DiopterGridRow,
} from "../domain/diopterMatrix";
import { useBatchEditor, type PendingRowChange } from "../hooks/useBatchEditor";
import { orchestrateCristalesCommit } from "../services/batchOrchestrator";
import type {
  BaseOptica,
  CristalDTO,
  MaterialCristal,
  TratamientoCristal,
} from "../types/api";
import { formatClp } from "../utils/format";
import {
  BASE_LABELS,
  MATERIAL_LABELS,
  TRATAMIENTO_OPTIONS,
  type CristalPreset,
} from "./CristalModal";
import type { CristalSelectionPreset } from "./CristalesResumenView";
import { DraftRecoveryBanner } from "./editor/DraftRecoveryBanner";
import { EditSessionToolbar } from "./editor/EditSessionToolbar";
import { ReactiveDeltaCell } from "./editor/ReactiveDeltaCell";

const MATERIAL_OPTIONS: MaterialCristal[] = ["ORGANICO", "MINERAL", "POLICARBONATO", "TRIVEX"];
const BASE_OPTIONS: BaseOptica[] = ["BLANCO", "FOTO_GRIS", "FOTO_CAFE", "SOLAR"];
const INDICE_OPTIONS: { value: string; label: string }[] = [
  { value: "", label: "Todos los índices" },
  { value: "SIN_INDICE", label: "Sin índice (histórico)" },
  { value: "1.50", label: "1.50" },
  { value: "1.52", label: "1.52" },
  { value: "1.56", label: "1.56" },
  { value: "1.59", label: "1.59" },
  { value: "1.61", label: "1.61" },
  { value: "1.67", label: "1.67" },
  { value: "1.70", label: "1.70 (High Lite)" },
  { value: "1.74", label: "1.74" },
  { value: "1.80", label: "1.80 (High Lite)" },
];

interface CristalExcelRowProps {
  row: DiopterGridRow;
  change: PendingRowChange | undefined;
  isEditing: boolean;
  onAdjust: (rowKey: string, step: number, stockActual: number) => void;
  onPriceChange: (rowKey: string, original: number | null, next: number | null) => void;
}

const CristalExcelRow = memo(function CristalExcelRow({
  row,
  change,
  isEditing,
  onAdjust,
  onPriceChange,
}: CristalExcelRowProps) {
  const deltaStock = change?.deltaStock ?? 0;
  const priceDisplay =
    change?.nuevoPrecio !== undefined ? change.nuevoPrecio : row.precioUnitario;
  const isModified =
    deltaStock !== 0 || change?.nuevoPrecio !== undefined || change?.nuevoCosto !== undefined;

  return (
    <tr
      className={`excel-row ${row.stockActual === 0 && !isModified ? "row-zero" : ""} ${
        isModified ? "row-modified" : ""
      } ${row.esMayorA6 ? "row-high-power" : ""}`}
    >
      <td className="excel-priority mono">{row.esferaLabel}</td>
      <td className="excel-priority mono">{row.cilindroLabel}</td>
      <td className="excel-transp mono" title="Equivalencia óptica transpuesta">
        {row.transposicionLabel}
      </td>
      <td className="excel-priority num mono">
        <span
          className={`stock-cell-val ${
            row.stockActual === 0 ? "zero" : row.stockActual <= 2 ? "low" : "ok"
          }`}
        >
          {row.stockActual}
        </span>
      </td>
      <td className="excel-priority num mono">
        {isEditing ? (
          <input
            type="number"
            min={0}
            step={100}
            className="excel-inline-input mono"
            placeholder="—"
            value={priceDisplay ?? ""}
            onChange={(e) => {
              const raw = e.target.value.trim();
              if (raw === "") {
                onPriceChange(row.rowKey, row.precioUnitario, null);
              } else {
                const n = Number(raw);
                if (!Number.isNaN(n) && n >= 0) {
                  onPriceChange(row.rowKey, row.precioUnitario, Math.round(n));
                }
              }
            }}
          />
        ) : priceDisplay != null ? (
          formatClp(priceDisplay)
        ) : (
          <span className="muted-dash">—</span>
        )}
      </td>
      <td className="num mono excel-cost-col">
        {row.costoUnitario > 0 ? formatClp(row.costoUnitario) : <span className="muted-dash">—</span>}
      </td>

      <ReactiveDeltaCell
        rowKey={row.rowKey}
        stockActual={row.stockActual}
        deltaStock={deltaStock}
        isEditing={isEditing}
        onAdjust={onAdjust}
      />
    </tr>
  );
});

interface CristalesExcelPanelProps {
  initialPreset: CristalSelectionPreset | null;
  onOpenManualCreate: (preset: CristalPreset) => void;
  onBatchCommitted: () => void;
  onToast: (message: string, isError?: boolean) => void;
}

export function CristalesExcelPanel({
  initialPreset,
  onOpenManualCreate,
  onBatchCommitted,
  onToast,
}: CristalesExcelPanelProps) {
  // Filtros: Material (1), Base (1), Tratamientos (N exactos), Índice (1), Signos (+/-)
  const [material, setMaterial] = useState<MaterialCristal>(initialPreset?.material ?? "ORGANICO");
  const [baseOptica, setBaseOptica] = useState<BaseOptica>(initialPreset?.baseOptica ?? "BLANCO");
  const [tratamientos, setTratamientos] = useState<TratamientoCristal[]>(
    initialPreset?.tratamientos ?? []
  );
  const [indice, setIndice] = useState<string>("");
  const [positivos, setPositivos] = useState(true);
  const [negativos, setNegativos] = useState(true);
  const [ocultarStockCero, setOcultarStockCero] = useState(false);
  const [incluirMayoresA6, setIncluirMayoresA6] = useState(true);
  const [cilindroFiltro, setCilindroFiltro] = useState<number | null>(null);

  const [cristales, setCristales] = useState<CristalDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [committing, setCommitting] = useState(false);

  const reqSeq = useRef(0);

  // Aplicar preset cuando el usuario hace click en una tarjeta del Resumen
  useEffect(() => {
    if (!initialPreset) return;
    setMaterial(initialPreset.material);
    setBaseOptica(initialPreset.baseOptica);
    setTratamientos([...initialPreset.tratamientos]);
    setIndice("");
    setCilindroFiltro(null);
  }, [initialPreset]);

  // Regla automática Mineral + High Lite (1.70 o 1.80) => solo con stock + ingreso manual
  const isHighLiteAutoMode = isMineralHighLiteSelection(material, indice);
  useEffect(() => {
    if (isHighLiteAutoMode) {
      setOcultarStockCero(true);
      setIncluirMayoresA6(true);
    }
  }, [isHighLiteAutoMode]);

  const currentFilters = useMemo(
    () => ({
      material,
      baseOptica,
      tratamientos,
      indice,
      positivos,
      negativos,
      ocultarStockCero,
      incluirMayoresA6,
    }),
    [material, baseOptica, tratamientos, indice, positivos, negativos, ocultarStockCero, incluirMayoresA6]
  );

  const editor = useBatchEditor({
    ambito: "CRISTALES",
    currentFilters,
    autosaveIntervalMs: 15_000,
    onDraftError: (msg) => onToast(msg, true),
  });

  const loadMatrix = useCallback(async () => {
    const seq = ++reqSeq.current;
    setLoading(true);
    setError(null);
    try {
      const data = await api.obtenerMatrizCristales({
        material,
        baseOptica,
        tratamientos,
        indice: indice === "SIN_INDICE" ? undefined : indice,
        soloSinIndice: indice === "SIN_INDICE",
      });
      if (seq === reqSeq.current) {
        setCristales(data);
      }
    } catch (err) {
      if (seq === reqSeq.current) {
        setError(err instanceof ApiClientError ? err.message : "Error cargando matriz de cristales.");
      }
    } finally {
      if (seq === reqSeq.current) {
        setLoading(false);
      }
    }
  }, [material, baseOptica, tratamientos, indice]);

  useEffect(() => {
    void loadMatrix();
  }, [loadMatrix]);

  const rows = useMemo(
    () =>
      buildDiopterGridRows(cristales, {
        positivos,
        negativos,
        maxEsferaBase: 6,
        incluirMayoresA6ConStock: incluirMayoresA6,
        ocultarStockCero: isHighLiteAutoMode ? true : ocultarStockCero,
        cilindroSeleccionado: cilindroFiltro,
        pendingRowKeys: editor.pendingRowKeys,
      }),
    [
      cristales,
      positivos,
      negativos,
      incluirMayoresA6,
      isHighLiteAutoMode,
      ocultarStockCero,
      cilindroFiltro,
      editor.pendingRowKeys,
    ]
  );

  function toggleTratamiento(t: TratamientoCristal) {
    setTratamientos((prev) =>
      prev.includes(t) ? prev.filter((x) => x !== t) : [...prev, t].sort()
    );
  }

  async function handleFinalize() {
    setCommitting(true);
    setError(null);
    try {
      const result = await orchestrateCristalesCommit(rows, editor.pendingChanges, {
        material,
        baseOptica,
        tratamientos,
        indice,
        filtrosAplicados: currentFilters,
      });
      editor.clearAfterCommit();
      onToast(
        `Lote #${result.lote.id} aplicado: ${result.lote.totalItemsModificados} graduación(es) actualizadas (delta neto ${
          result.lote.deltaNeto >= 0 ? `+${result.lote.deltaNeto}` : result.lote.deltaNeto
        }).`
      );
      await loadMatrix();
      onBatchCommitted();
    } catch (err) {
      const msg =
        err instanceof ApiClientError
          ? err.message
          : err instanceof Error
            ? err.message
            : "No se pudo aplicar el lote de cristales.";
      setError(msg);
      onToast(msg, true);
    } finally {
      setCommitting(false);
    }
  }

  function handleRestoreDraft() {
    const filtros = editor.acceptRecoveredDraft();
    if (!filtros) return;
    if (typeof filtros.material === "string") setMaterial(filtros.material as MaterialCristal);
    if (typeof filtros.baseOptica === "string") setBaseOptica(filtros.baseOptica as BaseOptica);
    if (Array.isArray(filtros.tratamientos)) {
      setTratamientos(filtros.tratamientos as TratamientoCristal[]);
    }
    if (typeof filtros.indice === "string") setIndice(filtros.indice);
    if (typeof filtros.positivos === "boolean") setPositivos(filtros.positivos);
    if (typeof filtros.negativos === "boolean") setNegativos(filtros.negativos);
    if (typeof filtros.ocultarStockCero === "boolean") setOcultarStockCero(filtros.ocultarStockCero);
    if (typeof filtros.incluirMayoresA6 === "boolean") setIncluirMayoresA6(filtros.incluirMayoresA6);
    onToast("Borrador preliminar restaurado. Edición activa.");
  }

  function buildManualPreset(highLite = false): CristalPreset {
    return {
      material,
      baseOptica,
      tratamientos,
      indice: indice && indice !== "SIN_INDICE" ? indice : highLite ? "1.70" : "",
      nombreProducto: highLite ? "High Lite" : "",
    };
  }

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

      {/* Panel superior de filtros (se bloquea completamente al habilitar edición) */}
      <fieldset
        className={`excel-filters-card ${editor.isEditing ? "locked" : ""}`}
        disabled={editor.isEditing}
      >
        <div className="excel-filters-grid">
          {/* 1. Material (selección única) */}
          <div className="filter-block">
            <span className="filter-block-label">Material (1 elección)</span>
            <div className="choice-row">
              {MATERIAL_OPTIONS.map((m) => (
                <label key={m} className={`choice-pill ${material === m ? "active" : ""}`}>
                  <input
                    type="radio"
                    name="cristal-material"
                    checked={material === m}
                    onChange={() => setMaterial(m)}
                  />
                  <span>{MATERIAL_LABELS[m]}</span>
                </label>
              ))}
            </div>
          </div>

          {/* 2. Base óptica (selección única) */}
          <div className="filter-block">
            <span className="filter-block-label">Base óptica (1 elección)</span>
            <div className="choice-row">
              {BASE_OPTIONS.map((b) => (
                <label key={b} className={`choice-pill ${baseOptica === b ? "active" : ""}`}>
                  <input
                    type="radio"
                    name="cristal-base"
                    checked={baseOptica === b}
                    onChange={() => setBaseOptica(b)}
                  />
                  <span>{BASE_LABELS[b]}</span>
                </label>
              ))}
            </div>
          </div>

          {/* 3. Índice (selección única) */}
          <div className="filter-block">
            <label htmlFor="excel-indice" className="filter-block-label">
              Índice (1 elección)
            </label>
            <select
              id="excel-indice"
              className="input filter-select-compact"
              value={indice}
              onChange={(e) => setIndice(e.target.value)}
            >
              {INDICE_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>
        </div>

        {/* 4. Tratamientos (múltiples, coincidencia exacta) */}
        <div className="excel-filters-subrow">
          <div className="filter-block">
            <span className="filter-block-label">
              Tratamientos (múltiples · coincidencia exacta — sin marcar = Blanco puro)
            </span>
            <div className="choice-row">
              {TRATAMIENTO_OPTIONS.map((opt) => {
                const active = tratamientos.includes(opt.value);
                return (
                  <label key={opt.value} className={`choice-pill multi ${active ? "active" : ""}`}>
                    <input
                      type="checkbox"
                      checked={active}
                      onChange={() => toggleTratamiento(opt.value)}
                    />
                    <span>{opt.label}</span>
                  </label>
                );
              })}
            </div>
          </div>
        </div>

        {/* 5. Selector de fuerza / signo + controles de grilla acotada */}
        <div className="excel-filters-subrow split">
          <div className="filter-block">
            <span className="filter-block-label">Selector de fuerza esférica (0.00 → 6.00)</span>
            <div className="choice-row">
              <label className={`choice-pill sign-pos ${positivos ? "active" : ""}`}>
                <input
                  type="checkbox"
                  checked={positivos}
                  onChange={(e) => setPositivos(e.target.checked)}
                />
                <span>Positivos / Convexos / Hipermetropía (+)</span>
              </label>

              <label className={`choice-pill sign-neg ${negativos ? "active" : ""}`}>
                <input
                  type="checkbox"
                  checked={negativos}
                  onChange={(e) => setNegativos(e.target.checked)}
                />
                <span>Negativos / Cóncavos / Miopía (-)</span>
              </label>
            </div>
          </div>

          <div className="filter-block">
            <span className="filter-block-label">Opciones de grilla</span>
            <div className="choice-row">
              <label className="checkbox-inline">
                <input
                  type="checkbox"
                  checked={isHighLiteAutoMode ? true : ocultarStockCero}
                  disabled={isHighLiteAutoMode}
                  onChange={(e) => setOcultarStockCero(e.target.checked)}
                />
                <span>Ocultar stock 0</span>
              </label>

              <label className="checkbox-inline">
                <input
                  type="checkbox"
                  checked={incluirMayoresA6}
                  onChange={(e) => setIncluirMayoresA6(e.target.checked)}
                />
                <span>Incluir ESF &gt; 6.00 (hasta 12.00 con stock)</span>
              </label>
            </div>
          </div>
        </div>

        {/* Barra de salto rápido por cilindro (0.00 a -6.00) */}
        <div className="cyl-jump-bar" aria-label="Filtro rápido de cilindro">
          <span className="cyl-jump-label">Cilindro:</span>
          <button
            type="button"
            className={`cyl-chip ${cilindroFiltro === null ? "active" : ""}`}
            onClick={() => setCilindroFiltro(null)}
          >
            Todos (0.00 a -6.00)
          </button>
          {CYLINDER_STEPS.map((c) => (
            <button
              key={c}
              type="button"
              className={`cyl-chip mono ${cilindroFiltro === c ? "active" : ""}`}
              onClick={() => setCilindroFiltro(c)}
            >
              {formatDiopter(c)}
            </button>
          ))}
        </div>
      </fieldset>

      {/* Banner automático para Mineral High Lite (1.70 / 1.80) */}
      {isHighLiteAutoMode && (
        <div className="alert alert-info highlite-banner">
          <Info size={18} style={{ flexShrink: 0 }} />
          <div style={{ flex: 1 }}>
            <strong>Modo Mineral High Lite ({indice}) activado automáticamente:</strong> la tabla
            muestra solo cristales existentes con stock para evitar grillas vacías.
          </div>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={() => onOpenManualCreate(buildManualPreset(true))}
          >
            <Plus size={15} />
            <span>Ingreso manual High Lite</span>
          </button>
        </div>
      )}

      {/* Barra de sesión de edición desacoplada */}
      <EditSessionToolbar
        isEditing={editor.isEditing}
        hasChanges={editor.hasChanges}
        summary={editor.summary}
        savingDraft={editor.savingDraft}
        committing={committing}
        lastDraftSavedAt={editor.lastDraftSavedAt}
        disabledEnable={!positivos && !negativos}
        disabledEnableHint="Selecciona Positivos y/o Negativos para habilitar edición"
        onEnableEditing={editor.enableEditing}
        onSaveDraftNow={() => void editor.saveDraftNow()}
        onFinalize={() => void handleFinalize()}
        onCancel={() => void editor.cancelEditing()}
      />

      {/* Acciones rápidas sobre la tabla */}
      <div className="excel-meta-bar">
        <span>
          {loading
            ? "Cargando hoja de cristales..."
            : `${rows.length.toLocaleString("es-CL")} fila(s) en tabla · ${cristales.length} registro(s) en BD para ${MATERIAL_LABELS[material]} ${BASE_LABELS[baseOptica]}${
                tratamientos.length > 0 ? ` (${tratamientos.join(" + ")})` : ""
              }`}
        </span>
        <div style={{ display: "flex", gap: 8 }}>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => onOpenManualCreate(buildManualPreset(false))}
          >
            <Plus size={14} />
            <span>Agregar cristal &gt; 6.00 / manual</span>
          </button>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            disabled={editor.isEditing}
            onClick={() => void loadMatrix()}
            title="Recargar tabla desde BD"
          >
            <RefreshCw size={14} />
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          <span>{error}</span>
        </div>
      )}

      {!positivos && !negativos ? (
        <div className="empty-state">
          <h3>Selecciona al menos un signo de fuerza</h3>
          <p>Activa Positivos (+) y/o Negativos (-) en los filtros superiores.</p>
        </div>
      ) : (
        <section className="table-card excel-table-card">
          <div className="excel-table-scroll">
            <table className="excel-table">
              <thead>
                <tr>
                  <th className="col-priority">ESF</th>
                  <th className="col-priority">CIL</th>
                  <th className="col-transp">Transposición</th>
                  <th className="col-priority num">Stock</th>
                  <th className="col-priority num">Precio Unitario</th>
                  <th className="num">Costo</th>
                  <th className="center">Ajustar</th>
                  <th className="num">Cambio</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((row) => (
                  <CristalExcelRow
                    key={row.rowKey}
                    row={row}
                    change={editor.pendingChanges[row.rowKey]}
                    isEditing={editor.isEditing}
                    onAdjust={editor.applyDelta}
                    onPriceChange={editor.setPriceOverride}
                  />
                ))}
                {!loading && rows.length === 0 && (
                  <tr>
                    <td colSpan={8} style={{ textAlign: "center", padding: 32, color: "var(--ink-600)" }}>
                      No hay cristales con stock para estos filtros. Desmarca "Ocultar stock 0" o usa
                      "Agregar cristal manual".
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </section>
  );
}
