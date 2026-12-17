import type { BalanceResponse } from "../types/api";

function escapeCsvCell(value: string | number | null | undefined): string {
  const raw = value === null || value === undefined ? "" : String(value);
  if (raw.includes(";") || raw.includes('"') || raw.includes("\n") || raw.includes("\r")) {
    return `"${raw.replace(/"/g, '""')}"`;
  }
  return raw;
}

/**
 * Exporta el balance en CSV con BOM UTF-8 y separador ';' (ideal para Excel en es-CL).
 */
export function exportBalanceCsv(balance: BalanceResponse): void {
  const headers = [
    "Marca",
    "Código Modelo",
    "Variante",
    "Proveedor",
    "Precio CLP",
    "Stock",
    "Subtotal CLP",
  ];

  const rows = balance.items.map((item) =>
    [
      item.marca,
      item.codigoModelo,
      item.variante,
      item.proveedor ?? "",
      item.precio,
      item.stock,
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
      balance.totalUnidades,
      balance.valorizacionTotalClp,
    ]
      .map(escapeCsvCell)
      .join(";")
  );

  const csvContent = "\uFEFF" + [headers.join(";"), ...rows].join("\r\n");
  const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);

  const dateTag = new Date(balance.generadoEn).toISOString().slice(0, 10);
  const link = document.createElement("a");
  link.href = url;
  link.download = `optica-cruz-balance-${dateTag}.csv`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}
