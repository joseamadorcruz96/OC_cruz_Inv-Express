export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  token: string;
  tipo: string;
  usuario: string;
  rol: string;
  expiraEn: string;
}

export interface CurrentUserResponse {
  usuario: string;
  rol: string;
}

export interface ArmazonDTO {
  id: number;
  marca: string;
  codigoModelo: string;
  variante: string;
  precio: number;
  stock: number;
  proveedor: string | null;
  activo: boolean;
  version: number;
  actualizadoEn: string;
}

export interface ArmazonRequest {
  marca: string;
  codigoModelo: string;
  variante: string;
  precio: number;
  stock: number;
  proveedor: string | null;
  version?: number;
}

export type OrigenMovimiento = "MANUAL" | "VOZ" | "EDICION" | "CREACION" | "DESHACER";

export interface MovimientoStockDTO {
  id: number;
  armazonId: number;
  marca: string;
  codigoModelo: string;
  variante: string;
  usuario: string;
  delta: number;
  stockResultante: number;
  origen: OrigenMovimiento;
  nota: string | null;
  creadoEn: string;
}

export interface BalanceItemDTO {
  id: number;
  marca: string;
  codigoModelo: string;
  variante: string;
  precio: number;
  stock: number;
  subtotalClp: number;
  proveedor: string | null;
}

export interface BalanceResponse {
  generadoEn: string;
  totalModelos: number;
  totalUnidades: number;
  valorizacionTotalClp: number;
  sinStockCount: number;
  stockBajoCount: number;
  items: BalanceItemDTO[];
}

export type AccionVoz = "CREAR" | "SUMAR" | "RESTAR" | "CONSULTAR" | "DESCONOCIDA";

export interface VozIntentDTO {
  accion: AccionVoz;
  marca: string | null;
  codigoModelo: string | null;
  variante: string | null;
  precio: number | null;
  cantidad: number | null;
  proveedor: string | null;
}

export interface VozResponse {
  ejecutado: boolean;
  requiereConfirmacion: boolean;
  accion: AccionVoz;
  mensajeConfirmacion: string;
  datosExtraidos: VozIntentDTO | null;
  armazon: ArmazonDTO | null;
  candidatos: ArmazonDTO[];
}

export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
  codigo?: string;
  errores?: Record<string, string>;
}
