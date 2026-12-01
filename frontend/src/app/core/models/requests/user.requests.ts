import type { UserRole } from '../auth.models';

export interface CreateUserRequest {
  name: string;
  email: string;
  password: string;
  roles: UserRole[];
  isActive: boolean;
}

export interface UpdateUserRequest {
  name?: string;
  email?: string;
  roles?: UserRole[];
  isActive?: boolean;
}

export interface ResetPasswordRequest {
  newPassword: string;
}
