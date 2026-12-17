import { useCallback, useEffect, useState } from "react";
import { LayoutGrid, Plus, RefreshCw, Table2 } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type {
  ArmazonDTO,
  ArmazonRequest,
  MarcaDTO,
  ResumenMarcaArmazonDTO,
} from "../types/api";
import { ArmazonModal, type ArmazonDraft } from "./ArmazonModal";
import { ArmazonesExcelPanel } from "./ArmazonesExcelPanel";
import { ArmazonesResumenView } from "./ArmazonesResumenView";
import { VoiceAssistantBar } from "./VoiceAssistantBar";

interface SalaVentasViewProps {
  onToast: (message: string, isError?: boolean) => void;
}

type ArmazonSubTab = "resumen" | "tabla";

export function SalaVentasView({ onToast }: SalaVentasViewProps) {
  const [subTab, setSubTab] = useState<ArmazonSubTab>("resumen");
  const [selectedBrandId, setSelectedBrandId] = useState<number | null>(null);
  const [reloadToken, setReloadToken] = useState(0);

  const [marcas, setMarcas] = useState<MarcaDTO[]>([]);
  const [resumen, setResumen] = useState<ResumenMarcaArmazonDTO[]>([]);
  const [resumenLoading, setResumenLoading] = useState(true);
  const [resumenError, setResumenError] = useState<string | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingArmazon, setEditingArmazon] = useState<ArmazonDTO | null>(null);
  const [createDraft, setCreateDraft] = useState<ArmazonDraft | null>(null);

  const loadMarcas = useCallback(async () => {
    try {
      setMarcas(await api.listarMarcas("ARMAZONES"));
    } catch {
      // silencioso
    }
  }, []);

  const loadResumen = useCallback(async () => {
    setResumenLoading(true);
    setResumenError(null);
    try {
      setResumen(await api.obtenerResumenArmazones());
    } catch (err) {
      setResumenError(
        err instanceof ApiClientError ? err.message : "No se pudo cargar el resumen por marca."
      );
    } finally {
      setResumenLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadMarcas();
    void loadResumen();
  }, [loadMarcas, loadResumen]);

  async function handleSaveModal(payload: ArmazonRequest, existingId: number | null) {
    if (existingId != null) {
      const updated = await api.actualizarArmazon(existingId, payload);
      onToast(`Actualizado: ${updated.marca} ${updated.codigoModelo}`);
    } else {
      const created = await api.crearArmazon(payload);
      onToast(`Creado: ${created.marca} ${created.codigoModelo}`);
    }
    setReloadToken((n) => n + 1);
    void loadResumen();
  }

  async function handleDeleteArmazon(id: number) {
    await api.eliminarArmazon(id);
    onToast("Armazón archivado del catálogo activo.");
    setReloadToken((n) => n + 1);
    void loadResumen();
  }

  function handleMarcaCreated(nueva: MarcaDTO) {
    setMarcas((prev) =>
      [...prev.filter((m) => m.id !== nueva.id), nueva].sort((a, b) =>
        a.nombre.localeCompare(b.nombre, "es")
      )
    );
    onToast(`Marca "${nueva.nombre}" agregada al catálogo.`);
  }

  function openNewModal(draft?: ArmazonDraft) {
    setEditingArmazon(null);
    setCreateDraft(draft ?? null);
    setModalOpen(true);
  }

  function openEditModal(armazon: ArmazonDTO) {
    setEditingArmazon(armazon);
    setCreateDraft(null);
    setModalOpen(true);
  }

  return (
    <main className="container container-wide">
      <div className="cristales-header no-print">
        <div className="segmented-pills" role="tablist" aria-label="Vistas de armazones">
          <button
            type="button"
            role="tab"
            aria-selected={subTab === "resumen"}
            className={`seg-pill ${subTab === "resumen" ? "active" : ""}`}
            onClick={() => setSubTab("resumen")}
          >
            <LayoutGrid size={15} />
            <span>Resumen por Marca</span>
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
        </div>

        <div style={{ display: "flex", gap: 10 }}>
          <button type="button" className="btn btn-primary" onClick={() => openNewModal()}>
            <Plus size={18} />
            <span>Nuevo armazón</span>
          </button>
          {subTab === "resumen" && (
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => void loadResumen()}
              title="Actualizar resumen"
            >
              <RefreshCw size={16} />
            </button>
          )}
        </div>
      </div>

      {/* Asistente de voz compacto siempre disponible */}
      <div style={{ marginBottom: 16 }}>
        <VoiceAssistantBar
          onInventoryChanged={(msg) => {
            onToast(msg);
            setReloadToken((n) => n + 1);
            void loadResumen();
          }}
          onOpenCreateDraft={(draft) => openNewModal(draft)}
        />
      </div>

      {subTab === "resumen" ? (
        <ArmazonesResumenView
          resumen={resumen}
          loading={resumenLoading}
          error={resumenError}
          onSelectBrand={(marcaId) => {
            setSelectedBrandId(marcaId);
            setSubTab("tabla");
          }}
        />
      ) : (
        <ArmazonesExcelPanel
          marcas={marcas}
          initialMarcaId={selectedBrandId}
          reloadToken={reloadToken}
          onEditArmazon={openEditModal}
          onBatchCommitted={() => void loadResumen()}
          onToast={onToast}
        />
      )}

      {modalOpen && (
        <ArmazonModal
          armazon={editingArmazon}
          initialDraft={createDraft}
          marcas={marcas}
          onMarcaCreated={handleMarcaCreated}
          onClose={() => setModalOpen(false)}
          onSave={handleSaveModal}
          onDelete={handleDeleteArmazon}
        />
      )}
    </main>
  );
}
