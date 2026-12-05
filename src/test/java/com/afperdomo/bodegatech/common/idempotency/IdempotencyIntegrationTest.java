package com.afperdomo.bodegatech.common.idempotency;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementRepository;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba de punta a punta del mecanismo: dos POST idénticos con la misma clave
 * producen un solo movimiento y mueven el stock una sola vez.
 */
@AutoConfigureMockMvc
class IdempotencyIntegrationTest extends AbstractPostgresIntegrationSupport {

    private static final String PASSWORD = "Secret123!";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private MeasurementUnitRepository unitRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private WarehouseRepository warehouseRepository;
    @Autowired
    private InventoryRepository inventoryRepository;
    @Autowired
    private InventoryMovementRepository movementRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private User admin;
    private Product product;
    private Warehouse warehouse;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        admin = userRepository.saveAndFlush(User.builder()
                .name("Admin idempotencia")
                .email("idem-admin-" + suffix + "@example.com")
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .roles(Set.of(UserRole.ADMIN))
                .isActive(true)
                .build());

        Category category = categoryRepository.save(Category.builder()
                .name("Categoría " + suffix)
                .isActive(true)
                .build());
        MeasurementUnit unit = unitRepository.save(MeasurementUnit.builder()
                .name("Unidad " + suffix)
                .abbreviation("u" + suffix)
                .type(UnitType.QUANTITY)
                .isBaseUnit(true)
                .isActive(true)
                .build());
        product = productRepository.save(Product.builder()
                .name("Producto " + suffix)
                .description("Producto de prueba")
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .minStock(new BigDecimal("1.00"))
                .maxStock(new BigDecimal("100.00"))
                .sku("IDEM-" + suffix)
                .category(category)
                .unit(unit)
                .isActive(true)
                .build());
        warehouse = warehouseRepository.save(Warehouse.builder()
                .name("Bodega " + suffix)
                .code("IDEM-" + suffix)
                .location("Local")
                .description("Bodega de prueba")
                .isActive(true)
                .build());
    }

    @Test
    void replayingTheSamePostDoesNotDuplicateTheMovementOrTheStock() throws Exception {
        MockHttpSession session = login(admin.getEmail());
        String key = UUID.randomUUID().toString();
        String body = body(5);

        MvcResult first = mockMvc.perform(post("/api/movements")
                        .session(session)
                        .with(csrf())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        MvcResult replay = mockMvc.perform(post("/api/movements")
                        .session(session)
                        .with(csrf())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string(IdempotencyFilter.REPLAYED_HEADER, "true"))
                .andReturn();

        assertThat(replay.getResponse().getContentAsString())
                .isEqualTo(first.getResponse().getContentAsString());
        assertThat(movementRepository.count()).isEqualTo(1);
        Inventory inventory = inventoryRepository
                .findByProductIdAndWarehouseId(product.getId(), warehouse.getId())
                .orElseThrow();
        assertThat(inventory.getQuantity()).isEqualByComparingTo("5");
    }

    @Test
    void reusingTheKeyWithAnotherBodyIsRejected() throws Exception {
        MockHttpSession session = login(admin.getEmail());
        String key = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/movements")
                        .session(session)
                        .with(csrf())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(5)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/movements")
                        .session(session)
                        .with(csrf())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(7)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("cuerpo distinto")));

        assertThat(movementRepository.count()).isEqualTo(1);
    }

    @Test
    void missingKeyIsRejectedBeforeCreatingTheMovement() throws Exception {
        MockHttpSession session = login(admin.getEmail());

        mockMvc.perform(post("/api/movements")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(5)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['Idempotency-Key']").exists());

        assertThat(movementRepository.count()).isZero();
    }

    private String body(int quantity) {
        return """
                {
                  "type": "PURCHASE_ENTRY",
                  "warehouseId": "%s",
                  "referenceDocument": "FAC-IDEM",
                  "details": [{"productId": "%s", "quantity": %d}]
                }
                """.formatted(warehouse.getId(), product.getId(), quantity);
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","rememberMe":false}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
