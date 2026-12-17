export type UserRole = 'ADMIN' | 'DEPARTMENT_MANAGER' | 'EMPLOYEE';

export interface AuthUser {
  userId: number;
  email: string;
  role: UserRole;
  exp: number;
}

export interface LoginResponse {
  token: string;
}

export interface ApiErrorResponse {
  status: number;
  error: string;
  message: string;
  path: string;
  timestamp: string;
}
