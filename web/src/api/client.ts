import type {
  ArmazonDTO,
  ArmazonRequest,
  BalanceResponse,
  CurrentUserResponse,
  LoginRequest,
  LoginResponse,
  MovimientoStockDTO,
  OrigenMovimiento,
  ProblemDetail,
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

  buscarArmazones: (q: string, limit = 24) => {
    const params = new URLSearchParams();
    if (q.trim()) params.set("q", q.trim());
    params.set("limit", String(limit));
    return request<ArmazonDTO[]>(`/api/armazones/buscar?${params.toString()}`);
  },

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
};
