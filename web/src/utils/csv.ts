import type { BalanceCristalesResponse, BalanceResponse } from "../types/api";

function escapeCsvCell(value: string | number | null | undefined): string {
  const raw = value === null || value === undefined ? "" : String(value);
  if (raw.includes(";") || raw.includes('"') || raw.includes("\n") || raw.includes("\r")) {
    return `"${raw.replace(/"/g, '""')}"`;
  }
  return raw;
}

function downloadCsv(filename: string, headers: string[], rows: string[]): void {
  const csvContent = "\uFEFF" + [headers.join(";"), ...rows].join("\r\n");
  const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);

  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

/**
 * Exporta el balance de armazones en CSV con BOM UTF-8 y separador ';' (ideal para Excel en es-CL).
 */
export function exportBalanceCsv(balance: BalanceResponse): void {
  const headers = [
    "Marca",
    "Código Modelo",
    "Variante",
    "Ubicación",
    "Proveedor",
    "Costo CLP",
    "Precio CLP",
    "Stock",
    "Subtotal Costo CLP",
    "Subtotal Venta CLP",
  ];

  const rows = balance.items.map((item) =>
    [
      item.marca,
      item.codigoModelo,
      item.variante,
      item.ubicacion === "BODEGA" ? "Bodega" : "Sala de Venta",
      item.proveedor ?? "",
      item.costo,
      item.precio,
      item.stock,
      item.subtotalCostoClp,
      item.subtotalClp,
    ]
      .map(escapeCsvCell)
      .join(";")
  );

  rows.push("");
  rows.push(
    [
      "TOTAL GENERAL",
      `${balance.totalModelos} modelos`,
      "",
      "",
      "",
      "",
      "",
      balance.totalUnidades,
      balance.valorizacionCostoTotalClp,
      balance.valorizacionTotalClp,
    ]
      .map(escapeCsvCell)
      .join(";")
  );

  const dateTag = new Date(balance.generadoEn).toISOString().slice(0, 10);
  downloadCsv(`optica-cruz-balance-armazones-${dateTag}.csv`, headers, rows);
}

/**
 * Exporta el balance contable de cristales agrupado por familia en CSV (es-CL).
 */
export function exportBalanceCristalesCsv(balance: BalanceCristalesResponse): void {
  const headers = [
    "Familia Óptica",
    "Tipo",
    "Material",
    "Base",
    "Tratamientos",
    "SKUs",
    "Unidades",
    "Valorización Costo CLP",
    "Valorización Venta Ref CLP",
  ];

  const rows = balance.familias.map((fam) =>
    [
      fam.familiaEtiqueta,
      fam.tipoOptico,
      fam.material,
      fam.baseOptica,
      fam.tratamientos.join(" + "),
      fam.skus,
      fam.unidades,
      fam.valorizacionCostoClp,
      fam.valorizacionVentaClp,
    ]
      .map(escapeCsvCell)
      .join(";")
  );

  rows.push("");
  rows.push(
    [
      "TOTAL GENERAL CRISTALES",
      "",
      "",
      "",
      "",
      balance.totalSkus,
      balance.totalUnidades,
      balance.valorizacionCostoTotalClp,
      balance.valorizacionVentaTotalClp,
    ]
      .map(escapeCsvCell)
      .join(";")
  );

  const dateTag = new Date(balance.generadoEn).toISOString().slice(0, 10);
  downloadCsv(`optica-cruz-balance-cristales-${dateTag}.csv`, headers, rows);
}
