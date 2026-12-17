import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { api, getStoredToken, registerUnauthorizedHandler, setStoredToken } from "../api/client";
import type { CurrentUserResponse, LoginRequest } from "../types/api";

interface AuthContextValue {
  user: CurrentUserResponse | null;
  checking: boolean;
  login: (credentials: LoginRequest) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUserResponse | null>(null);
  const [checking, setChecking] = useState(true);

  const logout = useCallback(() => {
    setStoredToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    registerUnauthorizedHandler(() => {
      setUser(null);
    });

    const token = getStoredToken();
    if (!token) {
      setChecking(false);
      return;
    }

    api
      .me()
      .then((me) => setUser(me))
      .catch(() => {
        setStoredToken(null);
        setUser(null);
      })
      .finally(() => setChecking(false));
  }, []);

  const login = useCallback(async (credentials: LoginRequest) => {
    const res = await api.login(credentials);
    setStoredToken(res.token);
    setUser({ usuario: res.usuario, rol: res.rol });
  }, []);

  return (
    <AuthContext.Provider value={{ user, checking, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth debe usarse dentro de AuthProvider");
  }
  return ctx;
}
