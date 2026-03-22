package org.example;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

//ТК-16 – ТК-21: GET /api/1/item/{id} — получение объявления по id.

public class GetItemTest extends BaseTest {
    @Test
    @DisplayName("TK-16: Get existing item by valid id — check all response fields")
    void tk16_getExistingItem() {
        int sellerId = randomSellerId();
        Map<String, Object> body = buildItemBody(sellerId, "Телефон Samsung", 50000, 5, 50, 3);
        String id = createItem(body);

        RestAssured.given()
                .when()
                .get("/api/1/item/" + id)
                .then()
                .statusCode(200)
                .body("[0].id",                     equalTo(id))
                .body("[0].sellerId",               equalTo(sellerId))
                .body("[0].name",                   equalTo("Телефон Samsung"))
                .body("[0].price",                  equalTo(50000))
                .body("[0].statistics.likes",       equalTo(5))
                .body("[0].statistics.viewCount",   equalTo(50))
                .body("[0].statistics.contacts",    equalTo(3))
                .body("[0].createdAt",              notNullValue());
    }

    @Test
    @DisplayName("TK-17: Item data on GET matches data provided during creation")
    void tk17_itemDataMatchesCreation() {
        int sellerId = randomSellerId();
        String name  = "Ноутбук Lenovo";
        int price    = 80000;
        Map<String, Object> body = buildItemBody(sellerId, name, price, 7, 70, 4);
        String id = createItem(body);

        Response getResp = RestAssured.given()
                .when()
                .get("/api/1/item/" + id);
        getResp.then().statusCode(200);

        assertEquals(id,       getResp.<String>path("[0].id"),                  "id mismatch");
        assertEquals(sellerId, (int)   getResp.path("[0].sellerId"),            "sellerId mismatch");
        assertEquals(name,     getResp.<String>path("[0].name"),                "name mismatch");
        assertEquals(price,    (int)   getResp.path("[0].price"),               "price mismatch");
        assertEquals(7,        (int)   getResp.path("[0].statistics.likes"),    "likes mismatch");
        assertEquals(70,       (int)   getResp.path("[0].statistics.viewCount"),"viewCount mismatch");
        assertEquals(4,        (int)   getResp.path("[0].statistics.contacts"), "contacts mismatch");
    }

    @Test
    @DisplayName("TK-18: GET is idempotent — two requests return identical responses")
    void tk18_getIsIdempotent() {
        String id = createItem(buildItemBody(randomSellerId(), "Диван", 15000));

        Response resp1 = RestAssured.given().when().get("/api/1/item/" + id);
        Response resp2 = RestAssured.given().when().get("/api/1/item/" + id);

        resp1.then().statusCode(200);
        resp2.then().statusCode(200);

        assertEquals(resp1.body().asString(), resp2.body().asString(),
                "Repeated GET /api/1/item/{id} must return identical responses");
    }

    @Test
    @DisplayName("TK-19: Get item by non-existent id → 404")
    void tk19_nonExistentId() {
        RestAssured.given()
                .when()
                .get("/api/1/item/00000000-0000-0000-0000-000000000000")
                .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("TK-20: Get item with invalid id format (not UUID) → 400")
    void tk20_invalidIdFormat() {
        RestAssured.given()
                .when()
                .get("/api/1/item/invalid-id-format")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-21: Get deleted item returns 404")
    void tk21_getDeletedItem() {
        String id = createItem(buildItemBody(randomSellerId(), "Кресло", 5000));

        RestAssured.given()
                .when()
                .delete("/api/2/item/" + id)
                .then()
                .statusCode(200);

        RestAssured.given()
                .when()
                .get("/api/1/item/" + id)
                .then()
                .statusCode(404);
    }
}
