package org.example;

import io.restassured.RestAssured;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

//ТК-36 – ТК-41: DELETE /api/2/item/{id} — удаление объявления.
public class DeleteItemTest extends BaseTest {
    @Test
    @DisplayName("TK-36: Delete existing item → 200")
    void tk36_deleteExistingItem() {
        String id = createItem(buildItemBody(randomSellerId(), "Велосипед", 20000));

        RestAssured.given()
                .when()
                .delete("/api/2/item/" + id)
                .then()
                .statusCode(200);
    }

    @Test
    @DisplayName("TK-37: After deletion item is inaccessible on all endpoints")
    void tk37_deletedItemInaccessibleEverywhere() {
        int sellerId = randomSellerId();
        String id = createItem(buildItemBody(sellerId, "Самокат", 15000));

        // Delete
        RestAssured.given()
                .when()
                .delete("/api/2/item/" + id)
                .then()
                .statusCode(200);

        // GET /api/1/item/{id} → 404
        RestAssured.given()
                .when()
                .get("/api/1/item/" + id)
                .then()
                .statusCode(404);

        // GET /api/1/statistic/{id} → 404
        int statisticStatus = RestAssured.given()
                .when()
                .get("/api/1/statistic/" + id)
                .statusCode();

        assertEquals(404, statisticStatus,
                "БАГ: GET /api/1/statistic/{id} после удаления объявления вернул " + statisticStatus + " вместо 404.\n"
                + "Ожидаемое поведение: статистика удалённого объявления должна быть недоступна.\n"
                + "Фактическое поведение: сервер возвращает 200 и отдаёт статистику удалённого объявления.\n"
                + "Severity: Major. Утечка данных — статистика существует после удаления объявления.");

        // GET /api/1/{sellerID}/item → deleted item absent from list
        List<String> ids = RestAssured.given()
                .when()
                .get("/api/1/" + sellerId + "/item")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("id");

        assertFalse(ids.contains(id),
                "Deleted item must not appear in seller's item list");
    }

    @Test
    @DisplayName("TK-38: Repeated deletion of already-deleted item → 404, not 500")
    void tk38_doubleDeleteReturns404() {
        String id = createItem(buildItemBody(randomSellerId(), "Скейт", 3000));

        // First delete — 200
        RestAssured.given()
                .when()
                .delete("/api/2/item/" + id)
                .then()
                .statusCode(200);

        // Second delete — must not crash the server
        int status = RestAssured.given()
                .when()
                .delete("/api/2/item/" + id)
                .statusCode();

        assertNotEquals(500, status,
                "Server must not return 500 on repeated deletion of the same item");
        assertEquals(404, status,
                "Repeated deletion of an already-deleted item should return 404, got: " + status);
    }

    @Test
    @DisplayName("TK-39: Delete non-existent item → 404")
    void tk39_deleteNonExistentItem() {
        RestAssured.given()
                .when()
                .delete("/api/2/item/00000000-0000-0000-0000-000000000000")
                .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("TK-40: Delete with invalid id format (not UUID) → 400")
    void tk40_deleteInvalidIdFormat() {
        RestAssured.given()
                .when()
                .delete("/api/2/item/invalid-id-format")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-41: Delete with empty id in path → 404")
    void tk41_deleteEmptyId() {
        RestAssured.given()
                .when()
                .delete("/api/2/item/")
                .then()
                .statusCode(404);
    }
}
