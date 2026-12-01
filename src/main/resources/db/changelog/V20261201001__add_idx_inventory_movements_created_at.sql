-- ================================================================
-- V20261201001__add_idx_inventory_movements_created_at.sql
-- Índice para el resumen del dashboard: la serie de movimientos
-- y los conteos por día filtran por created_at.
-- ================================================================

CREATE INDEX idx_inventory_movements_created_at ON inventory_movements(created_at);
