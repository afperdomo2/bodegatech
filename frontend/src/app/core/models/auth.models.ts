export type UserRole = 'ADMIN' | 'OPERADOR';

export interface AuthUser {
  id: string;
  name: string;
  email: string;
  roles: UserRole[];
  isActive: boolean;
}

export interface LoginRequest {
  email: string;
  password: string;
  rememberMe: boolean;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}
