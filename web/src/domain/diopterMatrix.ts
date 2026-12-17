import type { CristalDTO, MaterialCristal } from "../types/api";

export interface DiopterGridRow {
  rowKey: string;
  esfera: number;
  cilindro: number;
  esferaLabel: string;
  cilindroLabel: string;
  transposicionLabel: string;
  cristal: CristalDTO | null;
  stockActual: number;
  precioUnitario: number | null;
  costoUnitario: number;
  esHistoricoTranspuesto: boolean;
  esMayorA6: boolean;
}

export interface DiopterMatrixOptions {
  positivos: boolean;
  negativos: boolean;
  maxEsferaBase?: number; // default 6.00
  incluirMayoresA6ConStock?: boolean;
  ocultarStockCero?: boolean;
  cilindroSeleccionado?: number | null; // opcional para filtrar un bloque de CIL específico
  pendingRowKeys?: Set<string>;
}

export const CYLINDER_STEPS: number[] = Array.from({ length: 25 }, (_, i) =>
  roundQuarter(-i * 0.25)
);

export function roundQuarter(val: number): number {
  const rounded = Math.round(val * 4) / 4;
  return Object.is(rounded, -0) ? 0 : rounded;
}

export function formatDiopter(val: number): string {
  const clean = Object.is(val, -0) ? 0 : val;
  const fixed = clean.toFixed(2);
  return clean > 0 ? `+${fixed}` : fixed;
}

export function diopterKey(esf: number, cil: number): string {
  return `${roundQuarter(esf).toFixed(2)}|${roundQuarter(cil).toFixed(2)}`;
}

export function computeTranspositionLabel(esf: number, cil: number): string {
  const cleanCil = roundQuarter(cil);
  if (cleanCil === 0) return "—";
  const transpEsf = roundQuarter(esf + cleanCil);
  const transpCil = roundQuarter(-cleanCil);
  return `${formatDiopter(transpEsf)}  ${formatDiopter(transpCil)}`;
}

/**
 * Normaliza cualquier cristal a notación estándar de cilindro negativo (<= 0.00).
 * Si viene en cilindro positivo (ej. histórico Excel 0.00 / +0.75), aplica transposición óptica
 * (+0.75 / -0.75) para que aparezca en su fila correspondiente sin perder stock.
 */
export function normalizeToNegativeCylinder(esf: number, cil: number): {
  esf: number;
  cil: number;
  wasTransposed: boolean;
} {
  const c = roundQuarter(cil);
  const e = roundQuarter(esf);
  if (c > 0) {
    return {
      esf: roundQuarter(e + c),
      cil: roundQuarter(-c),
      wasTransposed: true,
    };
  }
  return { esf: e, cil: c, wasTransposed: false };
}

/**
 * Regla de negocio: Mineral con índice High Lite (1.70 o 1.80) activa automáticamente
 * modo acotado ("solo con stock + ingreso manual").
 */
export function isMineralHighLiteSelection(material: MaterialCristal, indice: string): boolean {
  if (material !== "MINERAL") return false;
  const n = Number(indice);
  return n === 1.7 || n === 1.8;
}

/**
 * Construye la tabla dióptrica ordenada:
 * - Nivel 1: CIL desde 0.00 hasta -6.00 en pasos de -0.25.
 * - Nivel 2: ESF desde 0.00 subiendo de 0.25 en 0.25 hasta maxEsferaBase (6.00 por defecto),
 *   sin importar el signo (+0.25, +0.50... o -0.25, -0.50...).
 * - Si incluirMayoresA6ConStock=true, agrega al final de cada CIL las graduaciones existentes > 6.00 hasta 12.00.
 */
export function buildDiopterGridRows(
  cristales: CristalDTO[],
  options: DiopterMatrixOptions
): DiopterGridRow[] {
  const {
    positivos,
    negativos,
    maxEsferaBase = 6,
    incluirMayoresA6ConStock = false,
    ocultarStockCero = false,
    cilindroSeleccionado = null,
    pendingRowKeys,
  } = options;

  // Indexar cristales reales de BD por (esfNeg, cilNeg)
  const dbMap = new Map<string, { cristal: CristalDTO; wasTransposed: boolean }>();
  const extraHighByCil = new Map<string, Set<number>>();

  for (const c of cristales) {
    const norm = normalizeToNegativeCylinder(c.esfera, c.cilindro);
    const key = diopterKey(norm.esf, norm.cil);
    const existing = dbMap.get(key);
    // Preferir registro que ya está en cilindro negativo o el de mayor stock si hubiera colisión
    if (!existing || (existing.wasTransposed && !norm.wasTransposed) || c.stock > existing.cristal.stock) {
      dbMap.set(key, { cristal: c, wasTransposed: norm.wasTransposed });
    }

    const absEsf = Math.abs(norm.esf);
    if (absEsf > maxEsferaBase && absEsf <= 12) {
      const matchesSign = (norm.esf > 0 && positivos) || (norm.esf < 0 && negativos);
      if (matchesSign && (c.stock > 0 || (pendingRowKeys?.has(key) ?? false))) {
        const cilKey = norm.cil.toFixed(2);
        let set = extraHighByCil.get(cilKey);
        if (!set) {
          set = new Set<number>();
          extraHighByCil.set(cilKey, set);
        }
        set.add(norm.esf);
      }
    }
  }

  // Generar lista ordenada de esferas base 0.00 -> maxEsferaBase subiendo de 0.25 en 0.25
  const baseSpheres: number[] = [];
  if (positivos || negativos) {
    baseSpheres.push(0);
    const maxSteps = Math.round(maxEsferaBase * 4);
    for (let step = 1; step <= maxSteps; step++) {
      const mag = roundQuarter(step * 0.25);
      if (positivos) baseSpheres.push(mag);
      if (negativos) baseSpheres.push(roundQuarter(-mag));
    }
  }

  const cylinders =
    cilindroSeleccionado !== null
      ? [roundQuarter(cilindroSeleccionado)]
      : CYLINDER_STEPS;

  const rows: DiopterGridRow[] = [];

  for (const cil of cylinders) {
    const cilKey = cil.toFixed(2);
    const sphereSequence = [...baseSpheres];

    if (incluirMayoresA6ConStock) {
      const extras = extraHighByCil.get(cilKey);
      if (extras && extras.size > 0) {
        const sortedExtras = Array.from(extras).sort((a, b) => {
          const diff = Math.abs(a) - Math.abs(b);
          return diff !== 0 ? diff : b - a;
        });
        sphereSequence.push(...sortedExtras);
      }
    }

    for (const esf of sphereSequence) {
      const key = diopterKey(esf, cil);
      const match = dbMap.get(key);
      const stockActual = match ? match.cristal.stock : 0;
      const hasPending = pendingRowKeys?.has(key) ?? false;

      if (ocultarStockCero && stockActual === 0 && !hasPending) {
        continue;
      }

      rows.push({
        rowKey: key,
        esfera: esf,
        cilindro: cil,
        esferaLabel: formatDiopter(esf),
        cilindroLabel: formatDiopter(cil),
        transposicionLabel: computeTranspositionLabel(esf, cil),
        cristal: match ? match.cristal : null,
        stockActual,
        precioUnitario: match ? match.cristal.precioVenta : null,
        costoUnitario: match ? match.cristal.costo : 0,
        esHistoricoTranspuesto: match ? match.wasTransposed : false,
        esMayorA6: Math.abs(esf) > maxEsferaBase,
      });
    }
  }

  return rows;
}
