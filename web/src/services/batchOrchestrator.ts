import { api } from "../api/client";
import type { DiopterGridRow } from "../domain/diopterMatrix";
import type { PendingRowChange } from "../hooks/useBatchEditor";
import type {
  ArmazonDTO,
  BaseOptica,
  LoteArmazonItemRequest,
  LoteCristalItemRequest,
  LoteModificacionCompletoDTO,
  MaterialCristal,
  TratamientoCristal,
} from "../types/api";

export interface CristalesCommitContext {
  material: MaterialCristal;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
  indice: string; // "" | "SIN_INDICE" | "1.56" ...
  filtrosAplicados: Record<string, unknown>;
  nota?: string;
}

/**
 * Función orquestadora desacoplada para Cristales:
 * Inspecciona todas las filas visibles/existentes, filtra únicamente las que
 * registran un cambio efectivo (deltaStock != 0 o precio/costo editado), valida integridad
 * y dispara la petición atómica al backend.
 */
export async function orchestrateCristalesCommit(
  rows: DiopterGridRow[],
  pendingChanges: Record<string, PendingRowChange>,
  context: CristalesCommitContext
): Promise<LoteModificacionCompletoDTO> {
  const rowMap = new Map<string, DiopterGridRow>();
  for (const r of rows) {
    rowMap.set(r.rowKey, r);
  }

  const items: LoteCristalItemRequest[] = [];

  for (const [rowKey, change] of Object.entries(pendingChanges)) {
    const hasPriceEdit = change.nuevoPrecio !== undefined;
    const hasCostEdit = change.nuevoCosto !== undefined;
    if (change.deltaStock === 0 && !hasPriceEdit && !hasCostEdit) {
      continue;
    }

    const row = rowMap.get(rowKey);
    let esfera: number;
    let cilindro: number;
    let cristalId: number | null = null;
    let stockActual = 0;

    if (row) {
      esfera = row.esfera;
      cilindro = row.cilindro;
      cristalId = row.cristal ? row.cristal.id : null;
      stockActual = row.stockActual;
    } else {
      const [esfStr, cilStr] = rowKey.split("|");
      esfera = Number(esfStr);
      cilindro = Number(cilStr);
    }

    if (stockActual + change.deltaStock < 0) {
      throw new Error(
        `Stock insuficiente en ESF ${esfera.toFixed(2)} / CIL ${cilindro.toFixed(2)}.`
      );
    }

    items.push({
      cristalId,
      esfera,
      cilindro,
      deltaStock: change.deltaStock,
      nuevoPrecioVenta: hasPriceEdit ? change.nuevoPrecio : undefined,
      nuevoCosto: hasCostEdit ? change.nuevoCosto : undefined,
    });
  }

  if (items.length === 0) {
    throw new Error("No hay cambios pendientes para guardar.");
  }

  const indiceNum =
    context.indice && context.indice !== "SIN_INDICE" ? Number(context.indice) : null;

  return api.aplicarLoteCristales({
    material: context.material,
    baseOptica: context.baseOptica,
    tratamientos: context.tratamientos,
    indice: indiceNum != null && !Number.isNaN(indiceNum) ? indiceNum : null,
    filtrosAplicados: context.filtrosAplicados,
    nota: context.nota?.trim() || null,
    items,
  });
}

/**
 * Función orquestadora desacoplada para Armazones:
 * Recolecta solo los armazones con delta de stock o edición de precio/costo,
 * valida stock no negativo y despacha el lote atómico al backend.
 */
export async function orchestrateArmazonesCommit(
  armazones: ArmazonDTO[],
  pendingChanges: Record<string, PendingRowChange>,
  filtrosAplicados: Record<string, unknown>,
  nota?: string
): Promise<LoteModificacionCompletoDTO> {
  const byKey = new Map<string, ArmazonDTO>();
  for (const a of armazones) {
    byKey.set(String(a.id), a);
  }

  const items: LoteArmazonItemRequest[] = [];

  for (const [rowKey, change] of Object.entries(pendingChanges)) {
    const hasPriceEdit = change.nuevoPrecio !== undefined && change.nuevoPrecio !== null;
    const hasCostEdit = change.nuevoCosto !== undefined && change.nuevoCosto !== null;
    if (change.deltaStock === 0 && !hasPriceEdit && !hasCostEdit) {
      continue;
    }

    const arm = byKey.get(rowKey);
    const armazonId = Number(rowKey);
    if (Number.isNaN(armazonId)) continue;

    if (arm && arm.stock + change.deltaStock < 0) {
      throw new Error(
        `Stock insuficiente para ${arm.marca} ${arm.codigoModelo} (actual ${arm.stock}).`
      );
    }

    items.push({
      armazonId,
      deltaStock: change.deltaStock,
      nuevoPrecio: hasPriceEdit ? change.nuevoPrecio : undefined,
      nuevoCosto: hasCostEdit ? change.nuevoCosto : undefined,
    });
  }

  if (items.length === 0) {
    throw new Error("No hay cambios pendientes para guardar.");
  }

  return api.aplicarLoteArmazones({
    filtrosAplicados,
    nota: nota?.trim() || null,
    items,
  });
}
