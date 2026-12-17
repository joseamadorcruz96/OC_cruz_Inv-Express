const clpFormatter = new Intl.NumberFormat("es-CL", {
  style: "currency",
  currency: "CLP",
  maximumFractionDigits: 0,
});

const dateTimeFormatter = new Intl.DateTimeFormat("es-CL", {
  dateStyle: "medium",
  timeStyle: "short",
  timeZone: "America/Santiago",
});

export function formatClp(amount: number): string {
  return clpFormatter.format(amount);
}

export function formatDateTimeCL(isoString: string): string {
  try {
    return dateTimeFormatter.format(new Date(isoString));
  } catch {
    return isoString;
  }
}
