import { createContext, useContext, useMemo, useState, type ReactNode } from 'react';
import {
  clearStoredToken,
  getStoredToken,
  loginRequest,
  setStoredToken,
} from '../api/client';
import type { AuthUser, UserRole } from '../types/auth';

interface JwtPayload {
  sub?: string;
  userId?: number;
  roles?: string[];
  exp?: number;
}

interface AuthContextValue {
  user: AuthUser | null;
  token: string | null;
  login: (email: string, password: string) => Promise<void>;
  logout: () => void;
  hasRole: (...roles: UserRole[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function decodeJwt(token: string): AuthUser | null {
  try {
    const [, payloadSegment] = token.split('.');
    if (!payloadSegment) return null;

    const base64 = payloadSegment.replace(/-/g, '+').replace(/_/g, '/');
    const json = atob(base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '='));
    const payload = JSON.parse(json) as JwtPayload;

    if (!payload.sub || !payload.exp || payload.exp * 1000 < Date.now()) {
      return null;
    }

    const rawRole = payload.roles?.[0]?.replace(/^ROLE_/, '') ?? 'EMPLOYEE';
    const role: UserRole =
      rawRole === 'ADMIN' || rawRole === 'DEPARTMENT_MANAGER' ? rawRole : 'EMPLOYEE';

    return {
      userId: payload.userId ?? 0,
      email: payload.sub,
      role,
      exp: payload.exp,
    };
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() => {
    const stored = getStoredToken();
    if (!stored || !decodeJwt(stored)) {
      clearStoredToken();
      return null;
    }
    return stored;
  });

  const user = useMemo(() => (token ? decodeJwt(token) : null), [token]);

  const login = async (email: string, password: string) => {
    const response = await loginRequest(email, password);
    const decoded = decodeJwt(response.token);
    if (!decoded) {
      throw new Error('Received an invalid JWT token from server');
    }
    setStoredToken(response.token);
    setToken(response.token);
  };

  const logout = () => {
    clearStoredToken();
    setToken(null);
  };

  const hasRole = (...roles: UserRole[]) => {
    return user ? roles.includes(user.role) : false;
  };

  return (
    <AuthContext.Provider value={{ user, token, login, logout, hasRole }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
