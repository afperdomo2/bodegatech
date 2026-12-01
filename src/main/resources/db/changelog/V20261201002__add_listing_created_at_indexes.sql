-- ================================================================
-- V20261201002__add_listing_created_at_indexes.sql
-- Índices para los listados paginados: todos ordenan por created_at
-- por defecto y casi todos filtran por is_active (o deleted_at).
-- Compuestos (filtro habitual, created_at) para evitar seq scan + sort
-- sobre la tabla completa a medida que crece.
-- ================================================================

CREATE INDEX idx_products_is_active_created_at ON products(is_active, created_at);
CREATE INDEX idx_categories_is_active_created_at ON categories(is_active, created_at);
CREATE INDEX idx_suppliers_is_active_created_at ON suppliers(is_active, created_at);
CREATE INDEX idx_warehouses_is_active_created_at ON warehouses(is_active, created_at);
CREATE INDEX idx_units_is_active_created_at ON measurement_units(is_active, created_at);

-- Inventario: listado general y filtrado por bodega
CREATE INDEX idx_inventories_created_at ON inventories(created_at);
CREATE INDEX idx_inventories_warehouse_created_at ON inventories(warehouse_id, created_at);

-- Usuarios: el listado excluye eliminados y ordena por created_at
CREATE INDEX idx_users_deleted_at_created_at ON users(deleted_at, created_at);
