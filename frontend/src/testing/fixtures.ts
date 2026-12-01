import type {
  ApiResponse,
  AppError,
  PagedResponse,
  ProblemDetail,
  StatusStatsDto,
} from '../app/core/models/api.models';
import type { CategoryDetail, CategoryDto } from '../app/core/models/responses/category.responses';
import type {
  InventoryDto,
  InventoryStatsDto,
  InventorySummaryDto,
} from '../app/core/models/responses/inventory.responses';
import type {
  InventoryMovementDto,
  InventoryMovementSummaryDto,
  MovementDetailDto,
} from '../app/core/models/responses/movement.responses';
import type { DashboardSummaryDto } from '../app/core/models/responses/dashboard.responses';
import type { ReportSummaryDto } from '../app/core/models/responses/report.responses';
import type {
  ProductDetail,
  ProductDto,
  ProductImageDto,
  ProductStatsDto,
} from '../app/core/models/responses/product.responses';
import type { SupplierDto } from '../app/core/models/responses/supplier.responses';
import type {
  MeasurementUnitDetail,
  MeasurementUnitDto,
  MeasurementUnitRelatedDto,
} from '../app/core/models/responses/unit.responses';
import type { WarehouseDto } from '../app/core/models/responses/warehouse.responses';
import { MovementType } from '../app/core/constants/movement-type.constants';
import { UnitType } from '../app/core/constants/unit-type.constants';

/** Respuesta exitosa de la API. */
export function ok<T>(data: T, message?: string): ApiResponse<T> {
  return { success: true, data, ...(message ? { message } : {}) };
}

/** Respuesta paginada con valores coherentes por defecto. */
export function paged<T>(items: T[], overrides: Partial<PagedResponse<T>> = {}): PagedResponse<T> {
  const pageSize = overrides.pageSize ?? (items.length || 10);
  const totalElements = overrides.totalElements ?? items.length;
  const totalPages = overrides.totalPages ?? Math.max(1, Math.ceil(totalElements / pageSize));
  const currentPage = overrides.currentPage ?? 1;

  return {
    items,
    totalElements,
    totalPages,
    currentPage,
    pageSize,
    isLast: overrides.isLast ?? currentPage >= totalPages,
  };
}

/** Envelope paginado listo para devolver desde un `of()`. */
export function pagedOk<T>(
  items: T[],
  overrides: Partial<PagedResponse<T>> = {},
): ApiResponse<PagedResponse<T>> {
  return ok(paged(items, overrides));
}

/** RFC 9457 `ProblemDetail` con defaults de error de negocio. */
export function problemDetail(overrides: Partial<ProblemDetail> = {}): ProblemDetail {
  return {
    type: 'about:blank',
    title: 'Conflict',
    status: 409,
    detail: 'El recurso está en uso',
    instance: '/api/resource',
    timestamp: '2026-11-30T12:00:00',
    ...overrides,
  };
}

/** `ProblemDetail` de validación (400) con `errors` por campo. */
export function validationProblem(
  errors: Record<string, string>,
  overrides: Partial<ProblemDetail> = {},
): ProblemDetail {
  return problemDetail({
    title: 'Bad Request',
    status: 400,
    detail: 'Error de validación',
    errors,
    ...overrides,
  });
}

/** Error normalizado tal como lo produce `error.interceptor`. */
export function appError(overrides: Partial<AppError> = {}): AppError {
  return {
    status: 409,
    message: 'El recurso está en uso',
    ...overrides,
  };
}

/** Conteos por estado para cualquier listado con filtro activo/inactivo. */
export function statusStats(overrides: Partial<StatusStatsDto> = {}): StatusStatsDto {
  return { total: 10, active: 7, inactive: 3, ...overrides };
}

// ========== Productos ==========

export function productImage(overrides: Partial<ProductImageDto> = {}): ProductImageDto {
  return {
    id: 'img-1',
    url: 'https://cdn.example.com/products/product-1.jpg',
    thumbnailUrl: 'https://cdn.example.com/products/product-1-thumb.jpg',
    mediumUrl: 'https://cdn.example.com/products/product-1-medium.jpg',
    isMain: true,
    createdAt: '2026-11-01T10:00:00',
    ...overrides,
  };
}

export function product(overrides: Partial<ProductDto> = {}): ProductDto {
  return {
    id: 'prod-1',
    name: 'Laptop Lenovo ThinkPad',
    description: 'Laptop de trabajo',
    salePrice: 1250000.5,
    minStock: 2,
    maxStock: 20,
    sku: 'LAP-ELE-0001',
    categoryId: 'cat-1',
    categoryName: 'Electrónica',
    unitId: 'unit-1',
    unitName: 'Unidad',
    unitAbbreviation: 'und',
    mainImageUrl: 'https://cdn.example.com/products/product-1.jpg',
    barcode: '7701234567890',
    isActive: true,
    createdAt: '2026-10-01T09:00:00',
    ...overrides,
  };
}

export function productDetail(overrides: Partial<ProductDetail> = {}): ProductDetail {
  return {
    ...product(),
    costPrice: 900000,
    updatedAt: '2026-11-15T16:30:00',
    version: 3,
    images: [productImage()],
    supplier: { id: 'sup-1', name: 'Distribuidora Andina', nit: '900123456-7' },
    ...overrides,
  };
}

export function productStats(overrides: Partial<ProductStatsDto> = {}): ProductStatsDto {
  return { total: 24, active: 18, inactive: 6, ...overrides };
}

// ========== Categorías ==========

export function category(overrides: Partial<CategoryDto> = {}): CategoryDto {
  return {
    id: 'cat-1',
    name: 'Electrónica',
    description: 'Equipos y accesorios',
    isActive: true,
    createdAt: '2026-09-01T08:00:00',
    ...overrides,
  };
}

export function categoryDetail(overrides: Partial<CategoryDetail> = {}): CategoryDetail {
  return {
    ...category(),
    updatedAt: '2026-10-05T11:15:00',
    version: 2,
    ...overrides,
  };
}

// ========== Unidades ==========

export function unit(overrides: Partial<MeasurementUnitDto> = {}): MeasurementUnitDto {
  return {
    id: 'unit-1',
    name: 'Unidad',
    abbreviation: 'und',
    type: UnitType.QUANTITY,
    isActive: true,
    isBaseUnit: true,
    baseUnitId: null,
    conversionFactor: null,
    createdAt: '2026-09-02T08:00:00',
    ...overrides,
  };
}

export function unitDetail(overrides: Partial<MeasurementUnitDetail> = {}): MeasurementUnitDetail {
  return {
    ...unit(),
    updatedAt: '2026-10-06T09:20:00',
    version: 1,
    baseUnit: null,
    ...overrides,
  };
}

export function unitRelated(
  overrides: Partial<MeasurementUnitRelatedDto> = {},
): MeasurementUnitRelatedDto {
  return {
    id: 'unit-2',
    name: 'Caja',
    abbreviation: 'cja',
    conversionFactor: 12,
    ...overrides,
  };
}

// ========== Proveedores ==========

export function supplier(overrides: Partial<SupplierDto> = {}): SupplierDto {
  return {
    id: 'sup-1',
    name: 'Distribuidora Andina',
    nit: '900123456-7',
    contactName: 'Ana Pérez',
    email: 'compras@andina.com',
    phone: '3001234567',
    address: 'Calle 100 #20-30',
    isActive: true,
    createdAt: '2026-08-10T10:00:00',
    updatedAt: '2026-09-10T10:00:00',
    ...overrides,
  };
}

// ========== Bodegas ==========

export function warehouse(overrides: Partial<WarehouseDto> = {}): WarehouseDto {
  return {
    id: 'wh-1',
    name: 'Bodega principal',
    code: 'BOD-01',
    location: 'Sede norte',
    description: 'Almacenamiento principal',
    isActive: true,
    createdAt: '2026-08-11T10:00:00',
    updatedAt: '2026-09-11T10:00:00',
    ...overrides,
  };
}

// ========== Inventario ==========

export function inventorySummary(
  overrides: Partial<InventorySummaryDto> = {},
): InventorySummaryDto {
  return {
    id: 'inv-1',
    productId: 'prod-1',
    productName: 'Laptop Lenovo ThinkPad',
    productSku: 'LAP-ELE-0001',
    warehouseId: 'wh-1',
    warehouseName: 'Bodega principal',
    warehouseCode: 'BOD-01',
    quantity: 10,
    reservedQuantity: 2,
    availableQuantity: 8,
    minStock: 3,
    isLowStock: false,
    mainImageUrl: null,
    lastMovementAt: '2026-11-20T14:00:00',
    createdAt: '2026-10-01T09:00:00',
    ...overrides,
  };
}

export function inventory(overrides: Partial<InventoryDto> = {}): InventoryDto {
  return {
    id: 'inv-1',
    product: {
      id: 'prod-1',
      name: 'Laptop Lenovo ThinkPad',
      sku: 'LAP-ELE-0001',
      salePrice: 1250000.5,
      costPrice: 900000,
      minStock: 2,
      maxStock: 20,
      mainImageUrl: null,
    },
    warehouse: {
      id: 'wh-1',
      name: 'Bodega principal',
      code: 'BOD-01',
      location: 'Sede norte',
      description: 'Almacenamiento principal',
    },
    quantity: 10,
    reservedQuantity: 2,
    availableQuantity: 8,
    lastMovementAt: '2026-11-20T14:00:00',
    createdAt: '2026-10-01T09:00:00',
    updatedAt: '2026-11-20T14:00:00',
    version: 2,
    ...overrides,
  };
}

export function inventoryStats(overrides: Partial<InventoryStatsDto> = {}): InventoryStatsDto {
  return { total: 15, lowStock: 4, ...overrides };
}

// ========== Movimientos ==========

export function movementSummary(
  overrides: Partial<InventoryMovementSummaryDto> = {},
): InventoryMovementSummaryDto {
  return {
    id: 'mov-1',
    type: MovementType.PURCHASE_ENTRY,
    warehouseName: 'Bodega principal',
    warehouseCode: 'BOD-01',
    supplierName: 'Distribuidora Andina',
    referenceDocument: 'FAC-001',
    detailCount: 2,
    createdAt: '2026-11-20T14:00:00',
    ...overrides,
  };
}

export function movementDetail(overrides: Partial<MovementDetailDto> = {}): MovementDetailDto {
  return {
    id: 'movd-1',
    productId: 'prod-1',
    productName: 'Laptop Lenovo ThinkPad',
    productSku: 'LAP-ELE-0001',
    mainImageUrl: null,
    quantity: 5,
    previousStock: 5,
    currentStock: 10,
    createdAt: '2026-11-20T14:00:00',
    ...overrides,
  };
}

export function movement(overrides: Partial<InventoryMovementDto> = {}): InventoryMovementDto {
  return {
    id: 'mov-1',
    type: MovementType.PURCHASE_ENTRY,
    createdAt: '2026-11-20T14:00:00',
    updatedAt: '2026-11-20T14:00:00',
    version: 1,
    warehouse: { id: 'wh-1', name: 'Bodega principal', code: 'BOD-01' },
    supplier: { id: 'sup-1', name: 'Distribuidora Andina' },
    referenceDocument: 'FAC-001',
    observations: 'Ingreso por compra',
    detailCount: 1,
    details: [movementDetail()],
    ...overrides,
  };
}

// ========== Dashboard ==========

export function dashboardSummary(
  overrides: Partial<DashboardSummaryDto> = {},
): DashboardSummaryDto {
  return {
    kpis: {
      inventoryValue: 1245000,
      lowStockCount: 14,
      criticalStockCount: 2,
      activeWarehouses: 3,
      inactiveWarehouses: 2,
      movementsToday: 27,
      movementsTrendPct: 8,
    },
    movementSeries: [
      { date: '2026-11-25', entries: 120, exits: 85 },
      { date: '2026-11-26', entries: 0, exits: 40 },
    ],
    recentMovements: [
      {
        id: 'mov-1',
        type: MovementType.PURCHASE_ENTRY,
        warehouseName: 'Bodega Central',
        units: 50,
        itemCount: 1,
        occurredAt: '2026-11-20T14:00:00',
      },
      {
        id: 'mov-2',
        type: MovementType.SALE_EXIT,
        warehouseName: 'Bodega Norte',
        units: 5,
        itemCount: 1,
        occurredAt: '2026-11-19T09:00:00',
      },
    ],
    ...overrides,
  };
}

// ========== Reportes ==========

export function reportSummary(overrides: Partial<ReportSummaryDto> = {}): ReportSummaryDto {
  return {
    kpis: {
      exitVolume: 24592,
      exitVolumeTrendPct: 12.5,
      turnover: 4.8,
      stockoutIncidents: 12,
      stockoutIncidentsTrendPct: -14.3,
    },
    series: [
      { periodStart: '2026-11-23', entries: 3000, exits: 3200 },
      { periodStart: '2026-11-30', entries: 2800, exits: 3500 },
    ],
    topProducts: [
      { sku: 'PS-400-001', name: 'Panel Solar 400W', units: 1250, trend: 'UP' },
      { sku: 'CABLE-MC4-50', name: 'Cable Tipo MC4 50M', units: 890, trend: 'DOWN' },
      { sku: 'INV-HYB-006', name: 'Inversor Híbrido 6kW', units: 456, trend: 'FLAT' },
    ],
    ...overrides,
  };
}
