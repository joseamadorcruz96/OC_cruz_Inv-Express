import { useCallback, useEffect, useRef, useState } from "react";
import { Glasses, Plus, RefreshCw, Search, X } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type { ArmazonDTO, ArmazonRequest } from "../types/api";
import { ArmazonCard } from "./ArmazonCard";
import { ArmazonModal, type ArmazonDraft } from "./ArmazonModal";
import { VoiceAssistantBar } from "./VoiceAssistantBar";

interface SalaVentasViewProps {
  onToast: (message: string, isError?: boolean) => void;
}

export function SalaVentasView({ onToast }: SalaVentasViewProps) {
  const [query, setQuery] = useState("");
  const [items, setItems] = useState<ArmazonDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [busyIds, setBusyIds] = useState<Set<number>>(new Set());

  const [modalOpen, setModalOpen] = useState(false);
  const [editingArmazon, setEditingArmazon] = useState<ArmazonDTO | null>(null);
  const [createDraft, setCreateDraft] = useState<ArmazonDraft | null>(null);

  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const requestCounter = useRef(0);

  const loadArmazones = useCallback(async (searchText: string) => {
    const reqId = ++requestCounter.current;
    setLoading(true);
    setError(null);
    try {
      const data = await api.buscarArmazones(searchText, 24);
      if (reqId === requestCounter.current) {
        setItems(data);
      }
    } catch (err) {
      if (reqId === requestCounter.current) {
        setError(err instanceof ApiClientError ? err.message : "Error cargando armazones.");
      }
    } finally {
      if (reqId === requestCounter.current) {
        setLoading(false);
      }
    }
  }, []);

  // Búsqueda predictiva con debounce ultrarrápido (180 ms)
  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadArmazones(query);
    }, query ? 180 : 0);
    return () => window.clearTimeout(timer);
  }, [query, loadArmazones]);

  // Atajo '/' para enfocar búsqueda al instante en mostrador
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (
        e.key === "/" &&
        !modalOpen &&
        document.activeElement?.tagName !== "INPUT" &&
        document.activeElement?.tagName !== "TEXTAREA"
      ) {
        e.preventDefault();
        searchInputRef.current?.focus();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [modalOpen]);

  async function handleAdjustStock(armazon: ArmazonDTO, delta: number) {
    setBusyIds((prev) => new Set(prev).add(armazon.id));
    try {
      const updated = await api.ajustarStock(armazon.id, delta, "MANUAL");
      setItems((prev) => prev.map((it) => (it.id === updated.id ? updated : it)));
      const sign = delta > 0 ? `+${delta}` : String(delta);
      onToast(`${updated.marca} ${updated.codigoModelo}: ${sign} (stock ${updated.stock})`);
    } catch (err) {
      onToast(
        err instanceof ApiClientError ? err.message : "No se pudo actualizar el stock.",
        true
      );
    } finally {
      setBusyIds((prev) => {
        const next = new Set(prev);
        next.delete(armazon.id);
        return next;
      });
    }
  }

  async function handleSaveModal(payload: ArmazonRequest, existingId: number | null) {
    if (existingId != null) {
      const updated = await api.actualizarArmazon(existingId, payload);
      setItems((prev) => prev.map((it) => (it.id === updated.id ? updated : it)));
      onToast(`Actualizado: ${updated.marca} ${updated.codigoModelo}`);
    } else {
      const created = await api.crearArmazon(payload);
      setItems((prev) => [created, ...prev]);
      onToast(`Creado: ${created.marca} ${created.codigoModelo}`);
    }
  }

  async function handleDeleteArmazon(id: number) {
    await api.eliminarArmazon(id);
    setItems((prev) => prev.filter((it) => it.id !== id));
    onToast("Armazón archivado del catálogo activo.");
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
    <main className="container">
      <div className="sala-controls">
        <div className="search-row">
          <div className="search-box">
            <Search size={20} className="search-icon" />
            <input
              ref={searchInputRef}
              type="search"
              className="search-input"
              placeholder='Buscar por marca, modelo o color... (pulsa "/" para enfocar)'
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              aria-label="Buscar armazones"
            />
            {query && (
              <button
                type="button"
                className="search-clear"
                onClick={() => setQuery("")}
                aria-label="Limpiar búsqueda"
              >
                <X size={15} />
              </button>
            )}
          </div>

          <button type="button" className="btn btn-primary" onClick={() => openNewModal()}>
            <Plus size={18} />
            <span>Nuevo armazón</span>
          </button>

          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => void loadArmazones(query)}
            title="Recargar catálogo"
          >
            <RefreshCw size={16} />
          </button>
        </div>

        <VoiceAssistantBar
          onInventoryChanged={(msg) => {
            onToast(msg);
            void loadArmazones(query);
          }}
          onOpenCreateDraft={(draft) => openNewModal(draft)}
        />
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          <span>{error}</span>
        </div>
      )}

      <div className="results-meta">
        <span>
          {loading
            ? "Buscando..."
            : query.trim()
              ? `${items.length} resultado(s) para "${query.trim()}"`
              : `Últimos ${items.length} armazones modificados`}
        </span>
      </div>

      {!loading && items.length === 0 ? (
        <div className="empty-state">
          <Glasses size={36} color="#194D96" />
          <h3>No encontramos armazones</h3>
          <p>
            {query.trim()
              ? `No hubo coincidencias para "${query.trim()}". Puedes crear este modelo ahora.`
              : "Aún no hay armazones cargados en el catálogo activo."}
          </p>
          <button
            type="button"
            className="btn btn-primary"
            style={{ marginTop: 12 }}
            onClick={() => openNewModal(query.trim() ? { marca: query.trim() } : undefined)}
          >
            <Plus size={16} />
            <span>Agregar armazón</span>
          </button>
        </div>
      ) : (
        <div className="armazon-grid">
          {items.map((armazon) => (
            <ArmazonCard
              key={armazon.id}
              armazon={armazon}
              busy={busyIds.has(armazon.id)}
              onAdjustStock={handleAdjustStock}
              onEdit={openEditModal}
            />
          ))}
        </div>
      )}

      {modalOpen && (
        <ArmazonModal
          armazon={editingArmazon}
          initialDraft={createDraft}
          onClose={() => setModalOpen(false)}
          onSave={handleSaveModal}
          onDelete={handleDeleteArmazon}
        />
      )}
    </main>
  );
}
