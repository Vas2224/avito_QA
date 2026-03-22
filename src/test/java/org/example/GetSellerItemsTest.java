package org.example;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

//ТК-22 – ТК-28: GET /api/1/{sellerID}/item — список объявлений продавца.

public class GetSellerItemsTest extends BaseTest {

    @Test
    @DisplayName("TK-22: Seller with 2 items — response contains exactly 2 items with correct sellerId")
    void tk22_sellerWithTwoItems() {
        int sellerId = randomSellerId();

        createItem(buildItemBody(sellerId, "Товар 1", 10000));
        createItem(buildItemBody(sellerId, "Товар 2", 20000));

        Response response = RestAssured.given()
                .when()
                .get("/api/1/" + sellerId + "/item");

        response.then().statusCode(200);

        List<?> items = response.jsonPath().getList("$");
        assertEquals(2, items.size(),
                "Expected 2 items for sellerId=" + sellerId + ", got: " + items.size());

        response.then().body("sellerId", everyItem(equalTo(sellerId)));
    }

    @Test
    @DisplayName("TK-23: Seller with no items — response is an empty array")
    void tk23_sellerWithNoItems() {
        // A freshly generated random sellerId has no items with overwhelming probability.
        int sellerId = randomSellerId();

        RestAssured.given()
                .when()
                .get("/api/1/" + sellerId + "/item")
                .then()
                .statusCode(200)
                .body("$", hasSize(0));
    }

    @Test
    @DisplayName("TK-24: Response contains only items belonging to the requested seller")
    void tk24_noItemsFromOtherSellers() {
        int sellerId1 = randomSellerId();
        int sellerId2 = randomSellerId();

        String id1 = createItem(buildItemBody(sellerId1, "Товар продавца 1", 5000));
        String id2 = createItem(buildItemBody(sellerId2, "Товар продавца 2", 6000));

        Response response = RestAssured.given()
                .when()
                .get("/api/1/" + sellerId1 + "/item");

        response.then()
                .statusCode(200)
                .body("sellerId", everyItem(equalTo(sellerId1)));

        List<String> ids = response.jsonPath().getList("id");
        assertTrue(ids.contains(id1),
                "Response must contain item id1 belonging to sellerId=" + sellerId1);
        assertFalse(ids.contains(id2),
                "Response must NOT contain item id2 belonging to sellerId=" + sellerId2);
    }

    @Test
    @DisplayName("TK-25: GET seller items is idempotent — two requests return identical responses")
    void tk25_sellerItemsIdempotent() {
        int sellerId = randomSellerId();
        createItem(buildItemBody(sellerId, "Стул", 2000));

        Response resp1 = RestAssured.given().when().get("/api/1/" + sellerId + "/item");
        Response resp2 = RestAssured.given().when().get("/api/1/" + sellerId + "/item");

        resp1.then().statusCode(200);
        resp2.then().statusCode(200);

        assertEquals(resp1.body().asString(), resp2.body().asString(),
                "Repeated GET /api/1/{sellerID}/item must return identical responses");
    }

    @Test
    @DisplayName("TK-26: Invalid sellerID (string 'abc') → 400")
    void tk26_invalidSellerIdString() {
        RestAssured.given()
                .when()
                .get("/api/1/abc/item")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-27: [BUG] Negative sellerID '-333' → expected 400, API returns 200")
    void tk27_negativeSellerID() {
        int statusCode = RestAssured.given()
                .when()
                .get("/api/1/-333/item")
                .statusCode();

        assertEquals(400, statusCode,
                "БАГ: GET /api/1/-333/item вернул " + statusCode + " вместо 400.\n"
                + "Ожидаемое поведение: отрицательный sellerID является некорректным значением и должен отклоняться.\n"
                + "Фактическое поведение: сервер принимает запрос и возвращает 200 (пустой список или данные).\n"
                + "Severity: Major. Отсутствие валидации sellerID позволяет делать запросы с невалидными идентификаторами.");
    }

    @Test
    @DisplayName("TK-28: Seller items list decreases by 1 after one item is deleted")
    void tk28_sellerItemsUpdatedAfterDeletion() {
        int sellerId = randomSellerId();

        String id1 = createItem(buildItemBody(sellerId, "Товар 1", 1000));
        String id2 = createItem(buildItemBody(sellerId, "Товар 2", 2000));
        String id3 = createItem(buildItemBody(sellerId, "Товар 3", 3000));

        // Confirm 3 items exist
        RestAssured.given()
                .when()
                .get("/api/1/" + sellerId + "/item")
                .then()
                .statusCode(200)
                .body("$", hasSize(3));

        // Delete id2
        RestAssured.given()
                .when()
                .delete("/api/2/item/" + id2)
                .then()
                .statusCode(200);

        Response response = RestAssured.given()
                .when()
                .get("/api/1/" + sellerId + "/item");

        response.then()
                .statusCode(200)
                .body("$", hasSize(2));

        List<String> ids = response.jsonPath().getList("id");
        assertFalse(ids.contains(id2), "Deleted item id2 must not appear in seller's list");
        assertTrue(ids.contains(id1),  "id1 must still be in seller's list");
        assertTrue(ids.contains(id3),  "id3 must still be in seller's list");
    }
}
