import type {
  AmbitoEdicion,
  ArmazonDTO,
  ArmazonRequest,
  BalanceCristalesResponse,
  BalanceResponse,
  BaseOptica,
  BorradorDTO,
  BorradorRequest,
  CristalDTO,
  CristalRequest,
  CristalSearchParams,
  CurrentUserResponse,
  LoginRequest,
  LoginResponse,
  LoteArmazonesRequest,
  LoteCristalesRequest,
  LoteModificacionCompletoDTO,
  LoteModificacionDTO,
  MarcaDTO,
  MarcaRequest,
  MaterialArmazon,
  MaterialCristal,
  MovimientoCristalDTO,
  MovimientoStockDTO,
  OrigenMovimiento,
  ProblemDetail,
  ResumenCristalesResponse,
  ResumenMarcaArmazonDTO,
  TipoArmazon,
  TratamientoCristal,
  UbicacionArmazon,
  VozResponse,
} from "../types/api";

const API_BASE = (import.meta.env.VITE_API_BASE_URL || "http://localhost:8080").replace(/\/+$/, "");
const TOKEN_STORAGE_KEY = "optica_cruz_jwt_token";

export class ApiClientError extends Error {
  status: number;
  codigo?: string;
  errores?: Record<string, string>;

  constructor(message: string, status: number, codigo?: string, errores?: Record<string, string>) {
    super(message);
    this.name = "ApiClientError";
    this.status = status;
    this.codigo = codigo;
    this.errores = errores;
  }
}

export function getStoredToken(): string | null {
  try {
    return localStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
}

export function setStoredToken(token: string | null): void {
  try {
    if (token) {
      localStorage.setItem(TOKEN_STORAGE_KEY, token);
    } else {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
    }
  } catch {
    // ignore storage quota errors
  }
}

type UnauthorizedHandler = () => void;
let onUnauthorized: UnauthorizedHandler | null = null;

export function registerUnauthorizedHandler(handler: UnauthorizedHandler): void {
  onUnauthorized = handler;
}

async function request<T>(path: string, options: RequestInit = {}, withAuth = true): Promise<T> {
  const headers = new Headers(options.headers);
  if (!headers.has("Accept")) {
    headers.set("Accept", "application/json");
  }
  if (options.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (withAuth) {
    const token = getStoredToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...options,
      headers,
    });
  } catch {
    throw new ApiClientError(
      "No se pudo conectar con el servidor. Verifica que el backend esté encendido.",
      0,
      "SIN_CONEXION"
    );
  }

  if (response.status === 401 && withAuth) {
    setStoredToken(null);
    onUnauthorized?.();
  }

  if (!response.ok) {
    let detail = `Error HTTP ${response.status}`;
    let codigo: string | undefined;
    let errores: Record<string, string> | undefined;

    try {
      const pd = (await response.json()) as ProblemDetail;
      if (pd.detail) detail = pd.detail;
      else if (pd.title) detail = pd.title;
      codigo = pd.codigo;
      errores = pd.errores;
    } catch {
      // response body not JSON
    }

    throw new ApiClientError(detail, response.status, codigo, errores);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export const api = {
  health: () => request<{ status: string; timestamp: string }>("/api/health", { method: "GET" }, false),

  login: (payload: LoginRequest) =>
    request<LoginResponse>(
      "/api/auth/login",
      { method: "POST", body: JSON.stringify(payload) },
      false
    ),

  me: () => request<CurrentUserResponse>("/api/auth/me", { method: "GET" }),

  // --- Marcas ---
  listarMarcas: (ambito?: "ARMAZONES" | "CRISTALES" | "SOL") => {
    const params = new URLSearchParams();
    if (ambito) params.set("ambito", ambito);
    const qs = params.toString();
    return request<MarcaDTO[]>(`/api/marcas${qs ? `?${qs}` : ""}`);
  },

  buscarMarcasSimilares: (q: string, limit = 6) => {
    const params = new URLSearchParams();
    params.set("q", q.trim());
    params.set("limit", String(limit));
    return request<MarcaDTO[]>(`/api/marcas/similares?${params.toString()}`);
  },

  crearMarca: (payload: MarcaRequest) =>
    request<MarcaDTO>("/api/marcas", {
      method: "POST",
      body: JSON.stringify(payload),
    }),

  actualizarMarca: (id: number, payload: MarcaRequest) =>
    request<MarcaDTO>(`/api/marcas/${id}`, {
      method: "PUT",
      body: JSON.stringify(payload),
    }),

  // --- Armazones ---
  buscarArmazones: (
    q: string,
    limit = 30,
    filters?: {
      marcaId?: number | null;
      ubicacion?: UbicacionArmazon | "";
      tipos?: TipoArmazon[];
      materiales?: MaterialArmazon[];
    }
  ) => {
    const params = new URLSearchParams();
    if (q.trim()) params.set("q", q.trim());
    if (filters?.marcaId != null) params.set("marcaId", String(filters.marcaId));
    if (filters?.ubicacion) params.set("ubicacion", filters.ubicacion);
    if (filters?.tipos && filters.tipos.length > 0) {
      for (const t of filters.tipos) params.append("tipos", t);
    }
    if (filters?.materiales && filters.materiales.length > 0) {
      for (const m of filters.materiales) params.append("materiales", m);
    }
    params.set("limit", String(limit));
    return request<ArmazonDTO[]>(`/api/armazones/buscar?${params.toString()}`);
  },

  obtenerResumenArmazones: () =>
    request<ResumenMarcaArmazonDTO[]>("/api/armazones/resumen"),

  crearArmazon: (payload: ArmazonRequest) =>
    request<ArmazonDTO>("/api/armazones", {
      method: "POST",
      body: JSON.stringify(payload),
    }),

  actualizarArmazon: (id: number, payload: ArmazonRequest) =>
    request<ArmazonDTO>(`/api/armazones/${id}`, {
      method: "PUT",
      body: JSON.stringify(payload),
    }),

  eliminarArmazon: (id: number) =>
    request<void>(`/api/armazones/${id}`, {
      method: "DELETE",
    }),

  ajustarStock: (id: number, delta: number, origen: OrigenMovimiento = "MANUAL", nota?: string) =>
    request<ArmazonDTO>(`/api/armazones/${id}/stock`, {
      method: "PATCH",
      body: JSON.stringify({ delta, origen, nota: nota || null }),
    }),

  procesarVoz: (texto: string, ejecutar = false) =>
    request<VozResponse>(`/api/armazones/voz?ejecutar=${ejecutar ? "true" : "false"}`, {
      method: "POST",
      body: JSON.stringify({ texto }),
    }),

  obtenerBalance: () => request<BalanceResponse>("/api/armazones/balance"),

  obtenerMovimientos: (limit = 40) =>
    request<MovimientoStockDTO[]>(`/api/armazones/movimientos?limit=${limit}`),

  // --- Cristales ---
  obtenerResumenCristales: () =>
    request<ResumenCristalesResponse>("/api/cristales/resumen"),

  obtenerMatrizCristales: (params: {
    material: MaterialCristal;
    baseOptica: BaseOptica;
    tratamientos: TratamientoCristal[];
    indice?: string;
    soloSinIndice?: boolean;
  }) => {
    const qs = new URLSearchParams();
    qs.set("material", params.material);
    qs.set("baseOptica", params.baseOptica);
    for (const t of params.tratamientos) {
      qs.append("tratamientos", t);
    }
    if (params.soloSinIndice) {
      qs.set("soloSinIndice", "true");
    } else if (params.indice && params.indice.trim() !== "") {
      qs.set("indice", params.indice.trim());
    }
    return request<CristalDTO[]>(`/api/cristales/matriz?${qs.toString()}`);
  },

  buscarCristales: (params: CristalSearchParams) => {
    const qs = new URLSearchParams();
    if (params.esfera != null && params.esfera.trim() !== "") qs.set("esfera", params.esfera.trim());
    if (params.cilindro != null && params.cilindro.trim() !== "") qs.set("cilindro", params.cilindro.trim());
    if (params.incluirTransposicion !== undefined) {
      qs.set("incluirTransposicion", String(params.incluirTransposicion));
    }
    if (params.material) qs.set("material", params.material);
    if (params.baseOptica) qs.set("baseOptica", params.baseOptica);
    if (params.tipoOptico) qs.set("tipoOptico", params.tipoOptico);
    if (params.indice != null && params.indice.trim() !== "") qs.set("indice", params.indice.trim());
    if (params.marcaId != null) qs.set("marcaId", String(params.marcaId));
    if (params.tratamientos && params.tratamientos.length > 0) {
      for (const t of params.tratamientos) {
        qs.append("tratamientos", t);
      }
    }
    if (params.soloConStock) qs.set("soloConStock", "true");
    if (params.q && params.q.trim()) qs.set("q", params.q.trim());
    qs.set("limit", String(params.limit ?? 50));
    return request<CristalDTO[]>(`/api/cristales/buscar?${qs.toString()}`);
  },

  crearCristal: (payload: CristalRequest) =>
    request<CristalDTO>("/api/cristales", {
      method: "POST",
      body: JSON.stringify(payload),
    }),

  actualizarCristal: (id: number, payload: CristalRequest) =>
    request<CristalDTO>(`/api/cristales/${id}`, {
      method: "PUT",
      body: JSON.stringify(payload),
    }),

  eliminarCristal: (id: number) =>
    request<void>(`/api/cristales/${id}`, {
      method: "DELETE",
    }),

  ajustarStockCristal: (
    id: number,
    delta: number,
    origen: OrigenMovimiento = "MANUAL",
    nota?: string
  ) =>
    request<CristalDTO>(`/api/cristales/${id}/stock`, {
      method: "PATCH",
      body: JSON.stringify({ delta, origen, nota: nota || null }),
    }),

  obtenerBalanceCristales: () => request<BalanceCristalesResponse>("/api/cristales/balance"),

  obtenerMovimientosCristales: (limit = 40) =>
    request<MovimientoCristalDTO[]>(`/api/cristales/movimientos?limit=${limit}`),

  // --- Edición por Lotes, Borradores Preliminares e Historial (Snapshots) ---
  obtenerBorrador: (ambito: AmbitoEdicion) =>
    request<BorradorDTO | undefined>(`/api/edicion/borrador?ambito=${ambito}`),

  guardarBorrador: (payload: BorradorRequest) =>
    request<BorradorDTO>("/api/edicion/borrador", {
      method: "PUT",
      body: JSON.stringify(payload),
    }),

  eliminarBorrador: (ambito: AmbitoEdicion) =>
    request<void>(`/api/edicion/borrador?ambito=${ambito}`, {
      method: "DELETE",
    }),

  aplicarLoteCristales: (payload: LoteCristalesRequest) =>
    request<LoteModificacionCompletoDTO>("/api/edicion/lotes/cristales", {
      method: "POST",
      body: JSON.stringify(payload),
    }),

  aplicarLoteArmazones: (payload: LoteArmazonesRequest) =>
    request<LoteModificacionCompletoDTO>("/api/edicion/lotes/armazones", {
      method: "POST",
      body: JSON.stringify(payload),
    }),

  listarHistorialLotes: (ambito?: AmbitoEdicion, limit = 40) => {
    const qs = new URLSearchParams();
    if (ambito) qs.set("ambito", ambito);
    qs.set("limit", String(limit));
    return request<LoteModificacionDTO[]>(`/api/edicion/historial?${qs.toString()}`);
  },

  obtenerDetalleLote: (loteId: number) =>
    request<LoteModificacionCompletoDTO>(`/api/edicion/historial/${loteId}`),

  revertirLote: (loteId: number) =>
    request<LoteModificacionDTO>(`/api/edicion/historial/${loteId}/revertir`, {
      method: "POST",
    }),
};
