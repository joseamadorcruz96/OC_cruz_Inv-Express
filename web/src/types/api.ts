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

export interface MarcaDTO {
  id: number;
  nombre: string;
  aplicaArmazones: boolean;
  aplicaCristales: boolean;
  aplicaSol: boolean;
  activo: boolean;
}

export interface MarcaRequest {
  nombre: string;
  aplicaArmazones?: boolean;
  aplicaCristales?: boolean;
  aplicaSol?: boolean;
}

export type UbicacionArmazon = "SALA_VENTA" | "BODEGA";
export type TipoArmazon = "OPTICO" | "SOL";
export type MaterialArmazon =
  | "ACETATO"
  | "METALICO"
  | "TITANIO"
  | "TR90"
  | "MIXTO"
  | "NO_ESPECIFICADO";

export interface ArmazonDTO {
  id: number;
  marcaId: number;
  marca: string;
  codigoModelo: string;
  variante: string;
  precio: number;
  costo: number;
  stock: number;
  ubicacion: UbicacionArmazon;
  tipoArmazon: TipoArmazon;
  materialArmazon: MaterialArmazon;
  proveedor: string | null;
  activo: boolean;
  version: number;
  actualizadoEn: string;
}

export interface ArmazonRequest {
  marcaId?: number | null;
  marca?: string;
  codigoModelo: string;
  variante: string;
  precio: number;
  costo: number;
  stock: number;
  ubicacion: UbicacionArmazon;
  tipoArmazon?: TipoArmazon;
  materialArmazon?: MaterialArmazon;
  proveedor: string | null;
  version?: number;
}

export interface ResumenMarcaArmazonDTO {
  marcaId: number;
  marca: string;
  totalModelos: number;
  totalUnidades: number;
  unidadesSala: number;
  unidadesBodega: number;
  modelosOpticos: number;
  modelosSol: number;
  valorizacionCostoClp: number;
  valorizacionVentaClp: number;
}

export type OrigenMovimiento =
  | "MANUAL"
  | "VOZ"
  | "EDICION"
  | "CREACION"
  | "IMPORTACION"
  | "DESHACER";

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
  marcaId: number;
  marca: string;
  codigoModelo: string;
  variante: string;
  ubicacion: UbicacionArmazon;
  precio: number;
  costo: number;
  stock: number;
  subtotalClp: number;
  subtotalCostoClp: number;
  proveedor: string | null;
}

export interface BalanceResponse {
  generadoEn: string;
  totalModelos: number;
  totalUnidades: number;
  valorizacionTotalClp: number;
  valorizacionCostoTotalClp: number;
  sinStockCount: number;
  stockBajoCount: number;
  items: BalanceItemDTO[];
}

export type MaterialCristal = "ORGANICO" | "MINERAL" | "POLICARBONATO" | "TRIVEX";
export type BaseOptica = "BLANCO" | "FOTO_GRIS" | "FOTO_CAFE" | "SOLAR";
export type TipoOptico = "ESFERICO" | "CILINDRICO" | "COMBINADO";
export type TratamientoCristal =
  | "AR"
  | "FILTRO_AZUL"
  | "POLARIZADO"
  | "UV"
  | "HIDROFOBICO"
  | "ESPEJADO";

export interface CristalDTO {
  id: number;
  marcaId: number | null;
  marcaNombre: string | null;
  material: MaterialCristal;
  indice: number | null;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
  esfera: number;
  cilindro: number;
  tipoOptico: TipoOptico;
  diametro: number | null;
  nombreProducto: string;
  costo: number;
  precioVenta: number | null;
  stock: number;
  activo: boolean;
  version: number;
  actualizadoEn: string;
  coincidenciaTranspuesta: boolean;
}

export interface CristalRequest {
  marcaId?: number | null;
  material: MaterialCristal;
  indice?: number | null;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
  esfera: number;
  cilindro: number;
  diametro?: number | null;
  nombreProducto: string;
  costo: number;
  precioVenta?: number | null;
  stock: number;
  version?: number;
}

export interface CristalSearchParams {
  esfera?: string;
  cilindro?: string;
  incluirTransposicion?: boolean;
  material?: MaterialCristal | "";
  baseOptica?: BaseOptica | "";
  tipoOptico?: TipoOptico | "";
  indice?: string;
  marcaId?: number | null;
  tratamientos?: TratamientoCristal[];
  soloConStock?: boolean;
  q?: string;
  limit?: number;
}

export interface ResumenSubgrupoCristalDTO {
  etiqueta: string;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
  skus: number;
  unidades: number;
  valorizacionCostoClp: number;
  valorizacionVentaClp: number;
}

export interface ResumenMaterialCristalDTO {
  material: MaterialCristal;
  materialEtiqueta: string;
  totalSkus: number;
  totalUnidades: number;
  valorizacionCostoClp: number;
  valorizacionVentaClp: number;
  subgrupos: ResumenSubgrupoCristalDTO[];
}

export interface ResumenCristalesResponse {
  generadoEn: string;
  totalSkus: number;
  totalUnidades: number;
  valorizacionCostoTotalClp: number;
  valorizacionVentaTotalClp: number;
  materiales: ResumenMaterialCristalDTO[];
}

export interface BalanceCristalFamiliaDTO {
  familiaEtiqueta: string;
  tipoOptico: TipoOptico;
  material: MaterialCristal;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
  skus: number;
  unidades: number;
  valorizacionCostoClp: number;
  valorizacionVentaClp: number;
}

export interface BalanceCristalesResponse {
  generadoEn: string;
  totalSkus: number;
  totalUnidades: number;
  valorizacionCostoTotalClp: number;
  valorizacionVentaTotalClp: number;
  sinStockCount: number;
  stockBajoCount: number;
  familias: BalanceCristalFamiliaDTO[];
}

export interface MovimientoCristalDTO {
  id: number;
  cristalId: number;
  material: MaterialCristal;
  indice: number | null;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
  esfera: number;
  cilindro: number;
  nombreProducto: string;
  usuario: string;
  delta: number;
  stockResultante: number;
  origen: OrigenMovimiento;
  nota: string | null;
  creadoEn: string;
}

// --- Edición por lotes, borradores preliminares e historial con snapshots ---
export type AmbitoEdicion = "CRISTALES" | "ARMAZONES";

export interface BorradorDTO {
  id: number;
  usuario: string;
  ambito: AmbitoEdicion;
  filtros: Record<string, unknown>;
  cambios: Record<string, unknown>;
  actualizadoEn: string;
}

export interface BorradorRequest {
  ambito: AmbitoEdicion;
  filtros: Record<string, unknown>;
  cambios: Record<string, unknown>;
}

export interface LoteCristalItemRequest {
  cristalId: number | null;
  esfera: number;
  cilindro: number;
  deltaStock: number;
  nuevoPrecioVenta?: number | null;
  nuevoCosto?: number | null;
}

export interface LoteCristalesRequest {
  material: MaterialCristal;
  baseOptica: BaseOptica;
  tratamientos: TratamientoCristal[];
  indice?: number | null;
  filtrosAplicados: Record<string, unknown>;
  nota?: string | null;
  items: LoteCristalItemRequest[];
}

export interface LoteArmazonItemRequest {
  armazonId: number;
  deltaStock: number;
  nuevoPrecio?: number | null;
  nuevoCosto?: number | null;
  nuevoTipo?: TipoArmazon | null;
  nuevoMaterial?: MaterialArmazon | null;
}

export interface LoteArmazonesRequest {
  filtrosAplicados: Record<string, unknown>;
  nota?: string | null;
  items: LoteArmazonItemRequest[];
}

export interface LoteModificacionDTO {
  id: number;
  ambito: AmbitoEdicion;
  usuario: string;
  filtrosAplicados: Record<string, unknown>;
  totalItemsModificados: number;
  deltaNeto: number;
  revertido: boolean;
  revertidoEn: string | null;
  revertidoPor: string | null;
  nota: string | null;
  creadoEn: string;
}

export interface LoteModificacionDetalleDTO {
  id: number;
  entidadId: number;
  etiqueta: string;
  estadoAnterior: Record<string, unknown> | null;
  estadoPosterior: Record<string, unknown>;
  deltaStock: number;
  stockAnterior: number;
  stockResultante: number;
}

export interface LoteModificacionCompletoDTO {
  lote: LoteModificacionDTO;
  detalles: LoteModificacionDetalleDTO[];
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
