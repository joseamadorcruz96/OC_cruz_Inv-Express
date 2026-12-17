import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { api, ApiClientError } from "../api/client";
import type { AmbitoEdicion, BorradorDTO } from "../types/api";

export interface PendingRowChange {
  deltaStock: number;
  nuevoPrecio?: number | null;
  nuevoCosto?: number | null;
}

export interface BatchEditorSummary {
  totalFilas: number;
  unidadesSumadas: number;
  unidadesRestadas: number;
  deltaNeto: number;
}

interface LocalDraftBackup {
  filtros: Record<string, unknown>;
  cambios: Record<string, PendingRowChange>;
  actualizadoEn: string;
}

interface UseBatchEditorOptions {
  ambito: AmbitoEdicion;
  currentFilters: Record<string, unknown>;
  autosaveIntervalMs?: number;
  onDraftError?: (message: string) => void;
}

function localStorageKey(ambito: AmbitoEdicion): string {
  return `optica_cruz_draft_v3_${ambito.toLowerCase()}`;
}

function readLocalBackup(ambito: AmbitoEdicion): LocalDraftBackup | null {
  try {
    const raw = localStorage.getItem(localStorageKey(ambito));
    if (!raw) return null;
    const parsed = JSON.parse(raw) as LocalDraftBackup;
    if (parsed && parsed.cambios && Object.keys(parsed.cambios).length > 0) {
      return parsed;
    }
    return null;
  } catch {
    return null;
  }
}

function writeLocalBackup(ambito: AmbitoEdicion, data: LocalDraftBackup | null): void {
  try {
    if (!data) {
      localStorage.removeItem(localStorageKey(ambito));
    } else {
      localStorage.setItem(localStorageKey(ambito), JSON.stringify(data));
    }
  } catch {
    // ignore storage quota errors
  }
}

function isEmptyChange(c: PendingRowChange | undefined): boolean {
  if (!c) return true;
  return (
    (c.deltaStock === 0 || c.deltaStock == null) &&
    c.nuevoPrecio === undefined &&
    c.nuevoCosto === undefined
  );
}

/**
 * Hook genérico y 100% desacoplado de edición por lotes.
 * Reutilizado tanto por el panel tipo Excel de Cristales como por el de Armazones.
 * Maneja: bloqueo de filtros, deltas reactivos por fila, autoguardado recurrente de emergencia
 * y recuperación/limpieza de borradores preliminares.
 */
export function useBatchEditor({
  ambito,
  currentFilters,
  autosaveIntervalMs = 15_000,
  onDraftError,
}: UseBatchEditorOptions) {
  const [isEditing, setIsEditing] = useState(false);
  const [pendingChanges, setPendingChanges] = useState<Record<string, PendingRowChange>>({});
  const [savingDraft, setSavingDraft] = useState(false);
  const [lastDraftSavedAt, setLastDraftSavedAt] = useState<string | null>(null);
  const [recoverableDraft, setRecoverableDraft] = useState<{
    filtros: Record<string, unknown>;
    cambios: Record<string, PendingRowChange>;
    actualizadoEn: string;
    source: "backend" | "local";
  } | null>(null);

  const dirtyRef = useRef(false);
  const filtersRef = useRef(currentFilters);
  const changesRef = useRef(pendingChanges);
  filtersRef.current = currentFilters;
  changesRef.current = pendingChanges;

  // Al montar, verificar si existe un borrador preliminar pendiente (en BD o respaldo local)
  useEffect(() => {
    let active = true;
    async function checkDraft() {
      try {
        const remote: BorradorDTO | undefined = await api.obtenerBorrador(ambito);
        if (!active) return;
        if (remote && remote.cambios && Object.keys(remote.cambios).length > 0) {
          setRecoverableDraft({
            filtros: remote.filtros ?? {},
            cambios: remote.cambios as Record<string, PendingRowChange>,
            actualizadoEn: remote.actualizadoEn,
            source: "backend",
          });
          return;
        }
      } catch {
        // fallback a localStorage
      }
      const local = readLocalBackup(ambito);
      if (active && local) {
        setRecoverableDraft({
          filtros: local.filtros,
          cambios: local.cambios,
          actualizadoEn: local.actualizadoEn,
          source: "local",
        });
      }
    }
    void checkDraft();
    return () => {
      active = false;
    };
  }, [ambito]);

  const persistDraft = useCallback(
    async (silent: boolean) => {
      const cambios = changesRef.current;
      if (Object.keys(cambios).length === 0) {
        return;
      }
      const nowIso = new Date().toISOString();
      writeLocalBackup(ambito, {
        filtros: filtersRef.current,
        cambios,
        actualizadoEn: nowIso,
      });

      setSavingDraft(true);
      try {
        const saved = await api.guardarBorrador({
          ambito,
          filtros: filtersRef.current,
          cambios,
        });
        dirtyRef.current = false;
        setLastDraftSavedAt(saved.actualizadoEn);
      } catch (err) {
        if (!silent && onDraftError) {
          onDraftError(
            err instanceof ApiClientError
              ? err.message
              : "No se pudo guardar el borrador en el servidor (respaldado localmente)."
          );
        }
        setLastDraftSavedAt(nowIso);
      } finally {
        setSavingDraft(false);
      }
    },
    [ambito, onDraftError]
  );

  // Autoguardado de emergencia en segundo plano cada X segundos mientras la edición está activa
  useEffect(() => {
    if (!isEditing) return;
    const id = window.setInterval(() => {
      if (dirtyRef.current && Object.keys(changesRef.current).length > 0) {
        void persistDraft(true);
      }
    }, autosaveIntervalMs);
    return () => window.clearInterval(id);
  }, [isEditing, autosaveIntervalMs, persistDraft]);

  const applyDelta = useCallback(
    (rowKey: string, step: number, stockActual: number) => {
      setPendingChanges((prev) => {
        const current = prev[rowKey] ?? { deltaStock: 0 };
        const nextDelta = current.deltaStock + step;
        if (stockActual + nextDelta < 0) {
          return prev; // Proteger contra stock proyectado negativo
        }
        const updated: PendingRowChange = { ...current, deltaStock: nextDelta };
        const nextMap = { ...prev };
        if (isEmptyChange(updated)) {
          delete nextMap[rowKey];
        } else {
          nextMap[rowKey] = updated;
        }
        dirtyRef.current = true;
        return nextMap;
      });
    },
    []
  );

  const setPriceOverride = useCallback(
    (rowKey: string, originalPrice: number | null, nextPrice: number | null) => {
      setPendingChanges((prev) => {
        const current = prev[rowKey] ?? { deltaStock: 0 };
        const updated: PendingRowChange = { ...current };
        if (nextPrice === originalPrice) {
          delete updated.nuevoPrecio;
        } else {
          updated.nuevoPrecio = nextPrice;
        }
        const nextMap = { ...prev };
        if (isEmptyChange(updated)) {
          delete nextMap[rowKey];
        } else {
          nextMap[rowKey] = updated;
        }
        dirtyRef.current = true;
        return nextMap;
      });
    },
    []
  );

  const setCostOverride = useCallback(
    (rowKey: string, originalCost: number, nextCost: number) => {
      setPendingChanges((prev) => {
        const current = prev[rowKey] ?? { deltaStock: 0 };
        const updated: PendingRowChange = { ...current };
        if (nextCost === originalCost) {
          delete updated.nuevoCosto;
        } else {
          updated.nuevoCosto = nextCost;
        }
        const nextMap = { ...prev };
        if (isEmptyChange(updated)) {
          delete nextMap[rowKey];
        } else {
          nextMap[rowKey] = updated;
        }
        dirtyRef.current = true;
        return nextMap;
      });
    },
    []
  );

  const enableEditing = useCallback(() => {
    setIsEditing(true);
  }, []);

  const cancelEditing = useCallback(async () => {
    setIsEditing(false);
    setPendingChanges({});
    setLastDraftSavedAt(null);
    dirtyRef.current = false;
    writeLocalBackup(ambito, null);
    try {
      await api.eliminarBorrador(ambito);
    } catch {
      // silencioso
    }
  }, [ambito]);

  const clearAfterCommit = useCallback(() => {
    setIsEditing(false);
    setPendingChanges({});
    setLastDraftSavedAt(null);
    setRecoverableDraft(null);
    dirtyRef.current = false;
    writeLocalBackup(ambito, null);
  }, [ambito]);

  const acceptRecoveredDraft = useCallback((): Record<string, unknown> | null => {
    if (!recoverableDraft) return null;
    const filtrosRestaurados = recoverableDraft.filtros;
    setPendingChanges(recoverableDraft.cambios);
    setLastDraftSavedAt(recoverableDraft.actualizadoEn);
    setRecoverableDraft(null);
    setIsEditing(true);
    dirtyRef.current = false;
    return filtrosRestaurados;
  }, [recoverableDraft]);

  const discardRecoveredDraft = useCallback(async () => {
    setRecoverableDraft(null);
    writeLocalBackup(ambito, null);
    try {
      await api.eliminarBorrador(ambito);
    } catch {
      // silencioso
    }
  }, [ambito]);

  const summary = useMemo<BatchEditorSummary>(() => {
    let totalFilas = 0;
    let unidadesSumadas = 0;
    let unidadesRestadas = 0;
    for (const ch of Object.values(pendingChanges)) {
      if (!isEmptyChange(ch)) {
        totalFilas++;
        if (ch.deltaStock > 0) unidadesSumadas += ch.deltaStock;
        if (ch.deltaStock < 0) unidadesRestadas += Math.abs(ch.deltaStock);
      }
    }
    return {
      totalFilas,
      unidadesSumadas,
      unidadesRestadas,
      deltaNeto: unidadesSumadas - unidadesRestadas,
    };
  }, [pendingChanges]);

  const pendingRowKeys = useMemo(
    () => new Set(Object.keys(pendingChanges)),
    [pendingChanges]
  );

  return {
    isEditing,
    pendingChanges,
    pendingRowKeys,
    summary,
    hasChanges: summary.totalFilas > 0,
    savingDraft,
    lastDraftSavedAt,
    recoverableDraft,
    enableEditing,
    cancelEditing,
    applyDelta,
    setPriceOverride,
    setCostOverride,
    saveDraftNow: () => persistDraft(false),
    clearAfterCommit,
    acceptRecoveredDraft,
    discardRecoveredDraft,
  };
}
