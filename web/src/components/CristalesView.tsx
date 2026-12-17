import { useCallback, useEffect, useState } from "react";
import {
  Download,
  FileSpreadsheet,
  LayoutGrid,
  Plus,
  Printer,
  RefreshCw,
  Table2,
} from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type {
  BalanceCristalesResponse,
  CristalDTO,
  CristalRequest,
  MarcaDTO,
  ResumenCristalesResponse,
  TipoOptico,
  TratamientoCristal,
} from "../types/api";
import { exportBalanceCristalesCsv } from "../utils/csv";
import { formatClp, formatDateTimeCL } from "../utils/format";
import { CristalesExcelPanel } from "./CristalesExcelPanel";
import {
  CristalesResumenView,
  type CristalSelectionPreset,
} from "./CristalesResumenView";
import {
  BASE_LABELS,
  CristalModal,
  MATERIAL_LABELS,
  type CristalPreset,
} from "./CristalModal";

interface CristalesViewProps {
  onToast: (message: string, isError?: boolean) => void;
}

type CristalSubTab = "resumen" | "tabla" | "balance";

const TIPO_LABELS: Record<TipoOptico, string> = {
  ESFERICO: "Esférico",
  CILINDRICO: "Cilíndrico",
  COMBINADO: "Combinado",
};

const TRAT_LABELS: Record<TratamientoCristal, string> = {
  AR: "AR",
  FILTRO_AZUL: "Filtro Azul",
  POLARIZADO: "Polarizado",
  UV: "UV",
  HIDROFOBICO: "Hidrofóbico",
  ESPEJADO: "Espejado",
};

export function CristalesView({ onToast }: CristalesViewProps) {
  const [subTab, setSubTab] = useState<CristalSubTab>("resumen");
  const [excelPreset, setExcelPreset] = useState<CristalSelectionPreset | null>(null);

  const [resumen, setResumen] = useState<ResumenCristalesResponse | null>(null);
  const [resumenLoading, setResumenLoading] = useState(true);
  const [resumenError, setResumenError] = useState<string | null>(null);

  const [balance, setBalance] = useState<BalanceCristalesResponse | null>(null);
  const [balanceLoading, setBalanceLoading] = useState(false);
  const [balanceError, setBalanceError] = useState<string | null>(null);

  const [marcas, setMarcas] = useState<MarcaDTO[]>([]);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingCristal, setEditingCristal] = useState<CristalDTO | null>(null);
  const [modalPreset, setModalPreset] = useState<CristalPreset | null>(null);

  const loadMarcas = useCallback(async () => {
    try {
      setMarcas(await api.listarMarcas("CRISTALES"));
    } catch {
      // silencioso
    }
  }, []);

  const loadResumen = useCallback(async () => {
    setResumenLoading(true);
    setResumenError(null);
    try {
      setResumen(await api.obtenerResumenCristales());
    } catch (err) {
      setResumenError(
        err instanceof ApiClientError ? err.message : "No se pudo cargar el resumen de cristales."
      );
    } finally {
      setResumenLoading(false);
    }
  }, []);

  const loadBalance = useCallback(async () => {
    setBalanceLoading(true);
    setBalanceError(null);
    try {
      setBalance(await api.obtenerBalanceCristales());
    } catch (err) {
      setBalanceError(
        err instanceof ApiClientError ? err.message : "No se pudo cargar el balance de cristales."
      );
    } finally {
      setBalanceLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadMarcas();
    void loadResumen();
  }, [loadMarcas, loadResumen]);

  useEffect(() => {
    if (subTab === "balance") {
      void loadBalance();
    }
  }, [subTab, loadBalance]);

  async function handleSaveModal(payload: CristalRequest, existingId: number | null) {
    if (existingId != null) {
      await api.actualizarCristal(existingId, payload);
      onToast("Cristal actualizado correctamente.");
    } else {
      await api.crearCristal(payload);
      onToast("Cristal registrado en inventario.");
    }
    void loadResumen();
    if (subTab === "balance") void loadBalance();
  }

  async function handleDeleteCristal(id: number) {
    await api.eliminarCristal(id);
    onToast("Cristal archivado del catálogo activo.");
    void loadResumen();
  }

  function handleMarcaCreated(nueva: MarcaDTO) {
    setMarcas((prev) =>
      [...prev.filter((m) => m.id !== nueva.id), nueva].sort((a, b) =>
        a.nombre.localeCompare(b.nombre, "es")
      )
    );
    onToast(`Marca de cristal "${nueva.nombre}" agregada.`);
  }

  return (
    <main className="container container-wide">
      <div className="cristales-header no-print">
        <div className="segmented-pills" role="tablist" aria-label="Vistas de cristales">
          <button
            type="button"
            role="tab"
            aria-selected={subTab === "resumen"}
            className={`seg-pill ${subTab === "resumen" ? "active" : ""}`}
            onClick={() => setSubTab("resumen")}
          >
            <LayoutGrid size={15} />
            <span>Resumen por Material</span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={subTab === "tabla"}
            className={`seg-pill ${subTab === "tabla" ? "active" : ""}`}
            onClick={() => setSubTab("tabla")}
          >
            <Table2 size={15} />
            <span>Tabla Excel (Edición)</span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={subTab === "balance"}
            className={`seg-pill ${subTab === "balance" ? "active" : ""}`}
            onClick={() => setSubTab("balance")}
          >
            <FileSpreadsheet size={15} />
            <span>Balance Contable</span>
          </button>
        </div>

        <div style={{ display: "flex", gap: 10 }}>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => {
              setEditingCristal(null);
              setModalPreset(null);
              setModalOpen(true);
            }}
          >
            <Plus size={18} />
            <span>Nuevo cristal</span>
          </button>
          {subTab !== "tabla" && (
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => (subTab === "resumen" ? void loadResumen() : void loadBalance())}
              title="Actualizar"
            >
              <RefreshCw size={16} />
            </button>
          )}
        </div>
      </div>

      {subTab === "resumen" && (
        <CristalesResumenView
          resumen={resumen}
          loading={resumenLoading}
          error={resumenError}
          onSelectGroup={(preset) => {
            setExcelPreset({ ...preset });
            setSubTab("tabla");
          }}
        />
      )}

      {subTab === "tabla" && (
        <CristalesExcelPanel
          initialPreset={excelPreset}
          onOpenManualCreate={(preset) => {
            setEditingCristal(null);
            setModalPreset(preset);
            setModalOpen(true);
          }}
          onBatchCommitted={() => void loadResumen()}
          onToast={onToast}
        />
      )}

      {subTab === "balance" && (
        <section>
          {balance && (
            <div className="print-only-header">
              <div>
                <h1>Óptica Cruz — Balance Contable de Cristales</h1>
                <p>Resumen agrupado por familia óptica en pesos chilenos (CLP)</p>
              </div>
              <div style={{ textAlign: "right" }}>
                <p className="mono">Emitido: {formatDateTimeCL(balance.generadoEn)}</p>
              </div>
            </div>
          )}

          <div className="balance-header no-print">
            <div>
              <h1>Balance Contable de Cristales</h1>
              <span style={{ fontSize: "0.86rem", color: "var(--ink-600)" }}>
                {balance
                  ? `Actualizado: ${formatDateTimeCL(balance.generadoEn)}`
                  : "Calculando balance por familia..."}
              </span>
            </div>

            <div className="balance-actions">
              <button
                type="button"
                className="btn btn-secondary"
                disabled={!balance}
                onClick={() => balance && exportBalanceCristalesCsv(balance)}
              >
                <Download size={16} />
                <span>Exportar CSV</span>
              </button>
              <button
                type="button"
                className="btn btn-primary"
                disabled={!balance}
                onClick={() => window.print()}
              >
                <Printer size={16} />
                <span>Imprimir / PDF</span>
              </button>
            </div>
          </div>

          {balanceError && (
            <div className="alert alert-error no-print" role="alert">
              <span>{balanceError}</span>
            </div>
          )}

          {balanceLoading && !balance ? (
            <div className="empty-state">
              <p>Calculando valorización contable de cristales...</p>
            </div>
          ) : balance ? (
            <>
              <section className="kpi-grid" aria-label="KPIs de balance de cristales">
                <div className="kpi-card featured">
                  <div className="kpi-label">Valorización a Costo</div>
                  <div className="kpi-value mono">{formatClp(balance.valorizacionCostoTotalClp)}</div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Valorización Venta Ref.</div>
                  <div className="kpi-value mono">{formatClp(balance.valorizacionVentaTotalClp)}</div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Cristales / SKUs Activos</div>
                  <div className="kpi-value mono">
                    {balance.totalUnidades.toLocaleString("es-CL")}{" "}
                    <span style={{ fontSize: "0.95rem", color: "var(--ink-600)", fontWeight: 600 }}>
                      ({balance.totalSkus} SKUs)
                    </span>
                  </div>
                </div>
                <div className="kpi-card">
                  <div className="kpi-label">Alertas de reposición</div>
                  <div className="kpi-value mono" style={{ fontSize: "1.2rem", marginTop: 4 }}>
                    <span style={{ color: "var(--danger-ink)" }}>{balance.sinStockCount} sin stock</span>
                    {" · "}
                    <span style={{ color: "var(--warn-ink)" }}>{balance.stockBajoCount} bajo</span>
                  </div>
                </div>
              </section>

              <section className="table-card">
                <div className="table-scroll">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Familia Óptica</th>
                        <th>Tipo</th>
                        <th>Material</th>
                        <th>Base</th>
                        <th>Tratamientos</th>
                        <th className="num">SKUs</th>
                        <th className="num">Unidades</th>
                        <th className="num">Valor Costo CLP</th>
                      </tr>
                    </thead>
                    <tbody>
                      {balance.familias.map((fam) => (
                        <tr key={fam.familiaEtiqueta}>
                          <td>
                            <strong>{fam.familiaEtiqueta}</strong>
                          </td>
                          <td>{TIPO_LABELS[fam.tipoOptico]}</td>
                          <td>{MATERIAL_LABELS[fam.material]}</td>
                          <td>{BASE_LABELS[fam.baseOptica]}</td>
                          <td>
                            {fam.tratamientos.length > 0
                              ? fam.tratamientos.map((t) => TRAT_LABELS[t] ?? t).join(" + ")
                              : "Sin capa"}
                          </td>
                          <td className="num mono">{fam.skus.toLocaleString("es-CL")}</td>
                          <td className="num mono">
                            <strong>{fam.unidades.toLocaleString("es-CL")}</strong>
                          </td>
                          <td className="num mono">
                            <strong>{formatClp(fam.valorizacionCostoClp)}</strong>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>
            </>
          ) : null}
        </section>
      )}

      {modalOpen && (
        <CristalModal
          cristal={editingCristal}
          initialPreset={modalPreset}
          marcas={marcas}
          onMarcaCreated={handleMarcaCreated}
          onClose={() => setModalOpen(false)}
          onSave={handleSaveModal}
          onDelete={handleDeleteCristal}
        />
      )}
    </main>
  );
}
