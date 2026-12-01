package com.afperdomo.bodegatech.seed;

import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Valida el changelog de desarrollo: aplica el maestro más los datos semilla y
 * comprueba que el stock sembrado sea coherente con su historial de movimientos.
 */
@TestPropertySource(properties =
        "spring.liquibase.change-log=classpath:db/changelog/db.changelog-dev.yaml")
class DevSeedChangelogIntegrationTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void seedChangelogLoadsConsistentSampleData() {
        assertThat(count("measurement_units")).isEqualTo(6);
        assertThat(count("categories")).isEqualTo(5);
        assertThat(count("suppliers")).isEqualTo(3);
        assertThat(count("warehouses")).isEqualTo(2);
        assertThat(count("products")).isEqualTo(12);
        assertThat(count("product_images")).isZero();
        assertThat(count("inventories")).isEqualTo(24);
        assertThat(count("inventory_movements")).isEqualTo(8);
        assertThat(count("movement_details")).isEqualTo(41);

        assertThat(countWhere("""
                SELECT count(*)
                FROM inventories i
                WHERE i.quantity <> (
                    SELECT coalesce(sum(CASE
                               WHEN m.type IN ('PURCHASE_ENTRY', 'TRANSFER_ENTRY', 'ADJUSTMENT_POS')
                               THEN d.quantity
                               ELSE -d.quantity
                           END), 0)
                    FROM movement_details d
                    JOIN inventory_movements m ON m.id = d.movement_id
                    WHERE d.product_id = i.product_id
                      AND m.warehouse_id = i.warehouse_id
                )
                """)).isZero();

        assertThat(countWhere("""
                SELECT count(*)
                FROM inventories i
                JOIN products p ON p.id = i.product_id
                WHERE p.min_stock IS NOT NULL
                  AND i.quantity < p.min_stock
                """)).isPositive();

        assertThat(countWhere("SELECT count(*) FROM products WHERE is_active = FALSE")).isPositive();

        assertThat(countWhere("""
                SELECT count(*)
                FROM inventory_movements
                WHERE created_at < now() - interval '60 days'
                   OR created_at > now()
                """)).isZero();
    }

    private int count(String table) {
        return countWhere("SELECT count(*) FROM " + table);
    }

    private int countWhere(String sql) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }
}
