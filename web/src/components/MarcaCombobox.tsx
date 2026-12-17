import { useEffect, useMemo, useRef, useState } from "react";
import { AlertTriangle, Check, ChevronDown, Plus, X } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type { MarcaDTO } from "../types/api";

interface MarcaComboboxProps {
  id: string;
  marcas: MarcaDTO[];
  selectedMarcaId: number | null;
  initialText?: string;
  ambito: "ARMAZONES" | "CRISTALES";
  required?: boolean;
  placeholder?: string;
  onSelect: (marca: MarcaDTO | null) => void;
  onMarcaCreated: (marca: MarcaDTO) => void;
}

function normalizeKey(value: string): string {
  return value
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]/g, "");
}

export function MarcaCombobox({
  id,
  marcas,
  selectedMarcaId,
  initialText = "",
  ambito,
  required = false,
  placeholder = "Buscar o crear marca...",
  onSelect,
  onMarcaCreated,
}: MarcaComboboxProps) {
  const selectedMarca = useMemo(
    () => marcas.find((m) => m.id === selectedMarcaId) ?? null,
    [marcas, selectedMarcaId]
  );

  const [inputText, setInputText] = useState(selectedMarca?.nombre ?? initialText);
  const [open, setOpen] = useState(false);
  const [similares, setSimilares] = useState<MarcaDTO[]>([]);
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  const wrapperRef = useRef<HTMLDivElement | null>(null);
  const searchSeq = useRef(0);

  useEffect(() => {
    if (selectedMarca) {
      setInputText(selectedMarca.nombre);
    }
  }, [selectedMarca]);

  useEffect(() => {
    const onDocClick = (e: MouseEvent) => {
      if (wrapperRef.current && !wrapperRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onDocClick);
    return () => document.removeEventListener("mousedown", onDocClick);
  }, []);

  const trimmed = inputText.trim();
  const normalizedTyped = normalizeKey(trimmed);

  const filtered = useMemo(() => {
    if (!trimmed) return marcas.slice(0, 40);
    const qNorm = normalizedTyped;
    return marcas
      .filter((m) => {
        const mNorm = normalizeKey(m.nombre);
        return mNorm.includes(qNorm) || m.nombre.toLowerCase().includes(trimmed.toLowerCase());
      })
      .slice(0, 25);
  }, [marcas, trimmed, normalizedTyped]);

  const exactMatch = useMemo(() => {
    if (!normalizedTyped) return null;
    return marcas.find((m) => normalizeKey(m.nombre) === normalizedTyped) ?? null;
  }, [marcas, normalizedTyped]);

  // Consultar pg_trgm en backend para alertar sobre marcas muy parecidas antes de crear
  useEffect(() => {
    if (!open || trimmed.length < 2 || exactMatch) {
      setSimilares([]);
      return;
    }
    const seq = ++searchSeq.current;
    const timer = window.setTimeout(async () => {
      try {
        const res = await api.buscarMarcasSimilares(trimmed, 5);
        if (seq === searchSeq.current) {
          setSimilares(res);
        }
      } catch {
        if (seq === searchSeq.current) {
          setSimilares([]);
        }
      }
    }, 200);
    return () => window.clearTimeout(timer);
  }, [open, trimmed, exactMatch]);

  async function handleCreateOnTheFly() {
    if (!trimmed || creating) return;
    setCreating(true);
    setCreateError(null);
    try {
      const created = await api.crearMarca({
        nombre: trimmed,
        aplicaArmazones: ambito === "ARMAZONES",
        aplicaCristales: ambito === "CRISTALES",
        aplicaSol: false,
      });
      onMarcaCreated(created);
      onSelect(created);
      setInputText(created.nombre);
      setSimilares([]);
      setOpen(false);
    } catch (err) {
      setCreateError(err instanceof ApiClientError ? err.message : "No se pudo crear la marca.");
    } finally {
      setCreating(false);
    }
  }

  function handleSelectItem(marca: MarcaDTO) {
    onSelect(marca);
    setInputText(marca.nombre);
    setCreateError(null);
    setOpen(false);
  }

  function handleClear() {
    onSelect(null);
    setInputText("");
    setCreateError(null);
    setSimilares([]);
  }

  return (
    <div className="combobox" ref={wrapperRef}>
      <div className="combobox-input-wrap">
        <input
          id={id}
          type="text"
          className="input combobox-input"
          placeholder={placeholder}
          value={inputText}
          required={required && selectedMarcaId == null}
          autoComplete="off"
          onFocus={() => setOpen(true)}
          onChange={(e) => {
            const next = e.target.value;
            setInputText(next);
            setCreateError(null);
            setOpen(true);
            if (selectedMarca && next.trim() !== selectedMarca.nombre) {
              onSelect(null);
            }
          }}
        />
        {inputText ? (
          <button
            type="button"
            className="combobox-action"
            onClick={handleClear}
            aria-label="Limpiar marca"
            title="Limpiar selección"
          >
            <X size={15} />
          </button>
        ) : (
          <button
            type="button"
            className="combobox-action"
            onClick={() => setOpen((o) => !o)}
            aria-label="Desplegar marcas"
          >
            <ChevronDown size={15} />
          </button>
        )}
      </div>

      {createError && <p className="combobox-error">{createError}</p>}

      {open && (
        <div className="combobox-menu" role="listbox">
          {similares.length > 0 && !exactMatch && (
            <div className="combobox-warning">
              <div className="combobox-warning-head">
                <AlertTriangle size={14} />
                <span>Marcas similares ya registradas:</span>
              </div>
              <div className="combobox-similar-chips">
                {similares.map((s) => (
                  <button
                    key={s.id}
                    type="button"
                    className="similar-chip"
                    onClick={() => handleSelectItem(s)}
                  >
                    Usar "{s.nombre}"
                  </button>
                ))}
              </div>
            </div>
          )}

          {filtered.length > 0 ? (
            <div className="combobox-list">
              {filtered.map((m) => {
                const isSelected = m.id === selectedMarcaId;
                return (
                  <button
                    key={m.id}
                    type="button"
                    role="option"
                    aria-selected={isSelected}
                    className={`combobox-option ${isSelected ? "selected" : ""}`}
                    onClick={() => handleSelectItem(m)}
                  >
                    <span>{m.nombre}</span>
                    {isSelected && <Check size={15} />}
                  </button>
                );
              })}
            </div>
          ) : (
            <div className="combobox-empty">Sin coincidencias exactas en el catálogo.</div>
          )}

          {trimmed.length >= 2 && !exactMatch && (
            <button
              type="button"
              className="combobox-create-btn"
              disabled={creating}
              onClick={() => void handleCreateOnTheFly()}
            >
              <Plus size={15} />
              <span>
                {creating ? "Creando marca..." : `Crear marca "${trimmed}" al vuelo`}
              </span>
            </button>
          )}
        </div>
      )}
    </div>
  );
}
