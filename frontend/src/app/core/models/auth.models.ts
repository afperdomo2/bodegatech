export type UserRole = 'ADMIN' | 'SUPERVISOR' | 'OPERADOR' | 'CONSULTOR';

export interface AuthUser {
  id: string;
  name: string;
  email: string;
  roles: UserRole[];
  isActive: boolean;
  lastLoginAt: string | null;
  createdAt: string;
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

export interface UpdateProfileRequest {
  name: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}
