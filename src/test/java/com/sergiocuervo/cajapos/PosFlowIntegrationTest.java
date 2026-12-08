package com.sergiocuervo.cajapos;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba la API completa (seguridad, controladores, servicios y base H2 con las migraciones de Flyway).
 * Cada prueba crea su propio cajero y productos para no depender de las demás.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PosFlowIntegrationTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    private String adminToken;

    @BeforeEach
    void loginAsAdmin() throws Exception {
        adminToken = login("admin", "Admin123*");
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"incorrecta\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Usuario o contraseña incorrectos"));
    }

    @Test
    void requestWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void requestWithInvalidTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Bearer token.falso.123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cashierCanListProductsButCannotCreateThem() throws Exception {
        String cashier = newCashier();

        perform(get("/api/products"), cashier).andExpect(status().isOk());
        perform(post("/api/products").content("""
                {"code":"X1","name":"Prueba","price":1000,"stock":1}"""), cashier)
                .andExpect(status().isForbidden());
        perform(get("/api/users"), cashier).andExpect(status().isForbidden());
    }

    @Test
    void cannotSellWithoutOpenCashSession() throws Exception {
        String cashier = newCashier();
        TestProduct product = newProduct("5000", 10);

        perform(post("/api/sales").content(sale(product.id(), 1, "CARD", null)), cashier)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Debes abrir la caja antes de registrar ventas"));
    }

    @Test
    void cannotOpenTwoCashSessions() throws Exception {
        String cashier = newCashier();
        openSession(cashier, "50000");

        perform(post("/api/cash-sessions/open").content("{\"openingAmount\":1000}"), cashier)
                .andExpect(status().isConflict());
    }

    @Test
    void fullShiftWithSalesVoidAndClosing() throws Exception {
        String cashier = newCashier();
        TestProduct product = newProduct("12500", 10);

        long sessionId = openSession(cashier, "50000");

        // Venta en efectivo: 2 x 12.500 = 25.000, paga con 30.000 -> vueltas 5.000
        perform(post("/api/sales").content(sale(product.id(), 2, "CASH", "30000")), cashier)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(25000.0))
                .andExpect(jsonPath("$.change").value(5000.0));

        // Venta con tarjeta que luego anula el administrador
        String cardSale = perform(post("/api/sales").content(sale(product.id(), 1, "CARD", null)), cashier)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long cardSaleId = ((Number) JsonPath.read(cardSale, "$.id")).longValue();

        // Solo el administrador puede anular
        perform(post("/api/sales/" + cardSaleId + "/void").content("{\"reason\":\"Error\"}"), cashier)
                .andExpect(status().isForbidden());
        perform(post("/api/sales/" + cardSaleId + "/void").content("{\"reason\":\"Producto equivocado\"}"), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VOIDED"));

        // El inventario solo descuenta la venta que quedó: 10 - 2 = 8
        perform(get("/api/products/code/" + product.code()), adminToken)
                .andExpect(jsonPath("$.stock").value(8));

        perform(get("/api/sales/current-session"), cashier)
                .andExpect(jsonPath("$", hasSize(2)));

        // Cierre: base 50.000 + efectivo 25.000 = 75.000 esperados; se cuentan 74.000 -> faltan 1.000
        perform(post("/api/cash-sessions/current/close").content("{\"countedAmount\":74000}"), cashier)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.salesCount").value(1))
                .andExpect(jsonPath("$.voidedSalesCount").value(1))
                .andExpect(jsonPath("$.salesTotal").value(25000.0))
                .andExpect(jsonPath("$.expectedCash").value(75000.0))
                .andExpect(jsonPath("$.difference").value(-1000.0));

        // Otro cajero no puede ver el reporte; el administrador sí
        perform(get("/api/cash-sessions/" + sessionId + "/report"), newCashier())
                .andExpect(status().isForbidden());
        perform(get("/api/cash-sessions/" + sessionId + "/report"), adminToken)
                .andExpect(status().isOk());
    }

    @Test
    void sellingMoreThanStockDoesNotChangeInventory() throws Exception {
        String cashier = newCashier();
        TestProduct product = newProduct("1000", 3);
        openSession(cashier, "0");

        perform(post("/api/sales").content(sale(product.id(), 5, "CARD", null)), cashier)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Stock insuficiente para " + product.name() + ": disponible 3"));

        perform(get("/api/products/code/" + product.code()), cashier).andExpect(jsonPath("$.stock").value(3));
    }

    @Test
    void invalidSaleRequestReturns400() throws Exception {
        String cashier = newCashier();

        perform(post("/api/sales").content("{\"items\":[],\"paymentMethod\":\"CASH\"}"), cashier)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Datos inválidos"));
    }

    @Test
    void deactivatedUserCannotLogIn() throws Exception {
        String username = "inactivo" + SEQUENCE.incrementAndGet();
        String body = perform(post("/api/users").content(user(username)), adminToken)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        perform(patch("/api/users/" + id + "/deactivate"), adminToken).andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Clave1234*\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- utilidades ----------

    private ResultActions perform(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private String login(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private String newCashier() throws Exception {
        String username = "cajero" + SEQUENCE.incrementAndGet();
        perform(post("/api/users").content(user(username)), adminToken).andExpect(status().isCreated());
        return login(username, "Clave1234*");
    }

    private TestProduct newProduct(String price, int stock) throws Exception {
        int number = SEQUENCE.incrementAndGet();
        TestProduct product = new TestProduct(0, "P" + number, "Producto " + number);
        String body = perform(post("/api/products").content("""
                {"code":"%s","name":"%s","price":%s,"stock":%d}""".formatted(product.code(), product.name(), price, stock)),
                adminToken)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        return new TestProduct(id, product.code(), product.name());
    }

    private long openSession(String token, String amount) throws Exception {
        String body = perform(post("/api/cash-sessions/open").content("{\"openingAmount\":" + amount + "}"), token)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private static String user(String username) {
        return """
                {"username":"%s","password":"Clave1234*","fullName":"Cajero de prueba","role":"CASHIER"}"""
                .formatted(username);
    }

    private record TestProduct(long id, String code, String name) {
    }

    private static String sale(long productId, int quantity, String method, String received) {
        return """
                {"items":[{"productId":%d,"quantity":%d}],"paymentMethod":"%s","amountReceived":%s}"""
                .formatted(productId, quantity, method, received);
    }
}
