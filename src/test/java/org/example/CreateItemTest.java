package org.example;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

// ТК-01 – ТК-15: POST /api/1/item — создание объявления.

public class CreateItemTest extends BaseTest {

    @Test
    @DisplayName("TK-01: Create item — response contains status with UUID; GET confirms all fields")
    void tk01_createItemWithValidData() {
        int sellerId = randomSellerId();
        Map<String, Object> body = buildItemBody(sellerId, "Телефон iPhone 17", 75000, 10, 100, 5);
        Response postResp = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item");
        postResp.then().statusCode(200);

        String status = postResp.path("status");
        assertNotNull(status, "Response must contain 'status' field");
        assertTrue(status.startsWith("Сохранили объявление"),
                "status should start with 'Сохранили объявление', got: " + status);

        String id = extractUuid(status);
        assertTrue(
                id.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"),
                "id extracted from status must be a valid UUID, got: " + id);

        // ── Step 2: GET — verify all item fields match the creation request ───
        Response getResp = RestAssured.given()
                .when()
                .get("/api/1/item/" + id);

        getResp.then().statusCode(200);

        assertEquals(id,                   getResp.<String>path("[0].id"),                  "id mismatch");
        assertEquals(sellerId,             (int) getResp.path("[0].sellerId"),               "sellerId mismatch");
        assertEquals("Телефон iPhone 17", getResp.<String>path("[0].name"),                 "name mismatch");
        assertEquals(75000,                (int) getResp.path("[0].price"),                  "price mismatch");
        assertEquals(10,                   (int) getResp.path("[0].statistics.likes"),       "likes mismatch");
        assertEquals(100,                  (int) getResp.path("[0].statistics.viewCount"),   "viewCount mismatch");
        assertEquals(5,                    (int) getResp.path("[0].statistics.contacts"),    "contacts mismatch");

        String createdAt = getResp.path("[0].createdAt");
        assertNotNull(createdAt, "createdAt should not be null");
        assertTrue(createdAt.matches("\\d{4}-\\d{2}-\\d{2}.*"),
                "createdAt should be a valid date string, got: " + createdAt);
    }

    @Test
    @DisplayName("TK-02: [BUG-03] Create item with minimum values (price=0, stats=0) → expected 200, API returns 400")
    void tk02_createItemWithMinValues() {
        Map<String, Object> body = buildItemBody(111111, "A", 0, 0, 0, 0);

        int statusCode = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .statusCode();

        assertEquals(200, statusCode,
                "БАГ-03: POST /api/1/item со stats={likes:0, viewCount:0, contacts:0} вернул " + statusCode + " вместо 200.\n"
                + "Ожидаемое поведение: числовой 0 — допустимое граничное значение для статистических полей.\n"
                + "Фактическое поведение: сервер возвращает 400 с сообщением 'поле likes обязательно'.\n"
                + "Причина: сервер использует falsy-проверку (if likes) вместо null-check.\n"
                + "Severity: Major. Нельзя создать объявление с нулевой статистикой.");
    }

    @Test
    @DisplayName("TK-03: Create item with maximum values (int max, 255-char name) — status contains UUID")
    void tk03_createItemWithMaxValues() {
        String maxName = "A".repeat(255);
        Map<String, Object> body = buildItemBody(999999, maxName,
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);

        Response resp = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item");

        resp.then().statusCode(200);

        String status = resp.path("status");
        assertNotNull(status, "Response must contain 'status' field");
        assertDoesNotThrow(() -> extractUuid(status),
                "Response status must contain a valid UUID, got: " + status);
    }

    @Test
    @DisplayName("TK-04: [BUG-03] Create item with price=0 and stats=0 → expected 200, API returns 400")
    void tk04_createItemPriceZero() {
        Map<String, Object> body = buildItemBody(randomSellerId(), "Телефон iPhone 17", 0, 0, 0, 0);

        int statusCode = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .statusCode();

        assertEquals(200, statusCode,
                "БАГ-03: POST /api/1/item с price=0 и stats={0,0,0} вернул " + statusCode + " вместо 200.\n"
                + "Ожидаемое поведение: price=0 — допустимое граничное значение согласно спецификации.\n"
                + "Фактическое поведение: сервер отклоняет запрос с 400 'поле likes обязательно' из-за нулевой статистики.\n"
                + "Примечание: нагрузочный тест (ТК-43) показал, что price=0 отвергается даже при ненулевых stats — falsy-check распространяется и на поле price.\n"
                + "Причина: та же, что в БАГ-03 — falsy-проверка числовых полей вместо null-check.\n"
                + "Severity: Major. Нельзя создать бесплатное объявление (price=0).");
    }

    @Test
    @DisplayName("TK-05: POST is not idempotent — two identical requests produce different UUIDs")
    void tk05_postIsNotIdempotent() {
        Map<String, Object> body = buildItemBody(randomSellerId(), "Телефон iPhone 17", 75000);
        String json = toJson(body);

        String status1 = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(json)
                .when()
                .post("/api/1/item")
                .then().statusCode(200)
                .extract().path("status");

        String status2 = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(json)
                .when()
                .post("/api/1/item")
                .then().statusCode(200)
                .extract().path("status");

        String id1 = extractUuid(status1);
        String id2 = extractUuid(status2);

        assertNotEquals(id1, id2,
                "Two identical POST requests must create different resources (different UUIDs)");
    }

    @Test
    @DisplayName("TK-06: Two items with the same sellerID get different UUIDs")
    void tk06_twoItemsSameSellerId() {
        int sellerId = randomSellerId();

        String id1 = createItem(buildItemBody(sellerId, "Объявление 1", 1000));
        String id2 = createItem(buildItemBody(sellerId, "Объявление 2", 2000));

        assertNotEquals(id1, id2,
                "Items created for the same sellerID must have different UUIDs");
    }

    @Test
    @DisplayName("TK-07: Create item without required field sellerID → 400")
    void tk07_missingSellerID() {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Телефон iPhone 17");
        body.put("price", 75000);

        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-08: Create item without required field name → 400")
    void tk08_missingName() {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerID", randomSellerId());
        body.put("price", 75000);

        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-09: Create item without required field price → 400")
    void tk09_missingPrice() {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerID", randomSellerId());
        body.put("name", "Телефон iPhone 17");

        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-10: Create item with empty body {} → 400")
    void tk10_emptyBody() {
        RestAssured.given()
                .contentType(ContentType.JSON)
                .body("{}")
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-11: Create item with sellerID as string 'abc' → 400")
    void tk11_sellerIdAsString() {
        String json = "{\"sellerID\":\"abc\",\"name\":\"Телефон iPhone 17\",\"price\":75000}";

        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(json)
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-12: [BUG] Create item with negative price → expected 400, API returns 200")
    void tk12_negativePrice() {
        Map<String, Object> body = buildItemBody(randomSellerId(), "Телефон iPhone 17", -75000);

        int statusCode = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .statusCode();

        assertEquals(400, statusCode,
                "БАГ: POST /api/1/item с price=-75000 вернул " + statusCode + " вместо 400.\n"
                + "Ожидаемое поведение: API должен отклонять отрицательные значения price как некорректные.\n"
                + "Фактическое поведение: сервер принимает запрос и создаёт объявление с отрицательной ценой.\n"
                + "Severity: Critical. Объявление с ценой ниже нуля является недопустимым бизнес-значением.");
    }

    @Test
    @DisplayName("TK-13: [BUG] Create item with name as whitespace ' ' → expected 400, API returns 200")
    void tk13_nameWhitespace() {
        Map<String, Object> body = buildItemBody(randomSellerId(), " ", 75000);

        int statusCode = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .statusCode();

        assertEquals(400, statusCode,
                "БАГ: POST /api/1/item с name=' ' (пробел) вернул " + statusCode + " вместо 400.\n"
                + "Ожидаемое поведение: API должен отклонять пустые и пробельные значения поля name.\n"
                + "Фактическое поведение: сервер принимает name=' ' и успешно создаёт объявление.\n"
                + "Severity: Major. Объявление с пустым/пробельным названием нарушает бизнес-логику.");
    }

    @Test
    @DisplayName("TK-14: Create item without Content-Type header → 400 or 415")
    void tk14_noContentTypeHeader() {
        String jsonBody = "{\"sellerID\":123456,\"name\":\"iPhone 17\",\"price\":75000}";

        int status = RestAssured.given()
                .body(jsonBody)
                .when()
                .post("/api/1/item")
                .statusCode();

        assertTrue(status == 400 || status == 415,
                "Expected 400 or 415 without Content-Type header, got: " + status);
    }

    @Test
    @DisplayName("TK-15: Create item with name of 2000 characters — document behavior")
    void tk15_longName2000chars() {
        String longName = "A".repeat(2000);
        Map<String, Object> body = buildItemBody(randomSellerId(), longName, 75000);

        int status = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .statusCode();
        assertTrue(status == 400 || status == 200,
                "Expected 400 (length limit enforced) or 200 (no limit). Got: " + status);
    }
}
