import type { UserRole } from './auth.models';

export interface UserSummaryDto {
  id: string;
  name: string;
  email: string;
  roles: UserRole[];
  isActive: boolean;
  lastLoginAt: string | null;
  createdAt: string;
  deletedAt: string | null;
}

export type UserDto = UserSummaryDto;

export interface UserDetail extends UserSummaryDto {
  updatedAt: string;
  version: number;
}

export interface UserStatsDto {
  total: number;
  active: number;
  inactive: number;
  deleted: number;
}
