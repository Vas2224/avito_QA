package org.example;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

//ТК-42 – ТК-47: Нефункциональные проверки — производительность, контракт API, надёжность.

public class NonFunctionalTest extends BaseTest {

    @Test
    @DisplayName("TK-42: POST /api/1/item response time < 2000 ms")
    void tk42_responseTimeCreate() {
        String json = toJson(buildItemBody(randomSellerId(), "Быстрый товар", 1000));

        long start = System.currentTimeMillis();

        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(json)
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(200);

        long elapsed = System.currentTimeMillis() - start;

        assertTrue(elapsed < 2000,
                "Response time " + elapsed + " ms exceeded the 2000 ms threshold");
    }

    @Test
    @DisplayName("TK-43: Load test — 100 POST requests, all succeed, total time ≤ 10 s, no 5xx")
    void tk43_loadTest100Requests() throws InterruptedException, ExecutionException {
        ExecutorService executor = Executors.newFixedThreadPool(20);
        List<Future<Integer>> futures = new ArrayList<>();

        long start = System.currentTimeMillis();

        for (int i = 0; i < 100; i++) {
            // price = (i+1)*100: начинаем с 100, чтобы избежать price=0 —
            // сервер отвергает нулевую цену (тот же falsy-check, что в БАГ-03).
            // Нагрузочный тест проверяет производительность, а не граничные значения.
            final String json = toJson(buildItemBody(randomSellerId(), "Нагрузка " + i, (i + 1) * 100));

            futures.add(executor.submit(() ->
                    RestAssured.given()
                            .contentType(ContentType.JSON)
                            .body(json)
                            .when()
                            .post("/api/1/item")
                            .statusCode()
            ));
        }

        executor.shutdown();
        boolean finished = executor.awaitTermination(30, TimeUnit.SECONDS);
        assertTrue(finished, "Not all 100 requests completed within 30 seconds");

        long totalMs = System.currentTimeMillis() - start;

        for (Future<Integer> future : futures) {
            int code = future.get();
            assertNotEquals(500, code,
                    "Received 500 Internal Server Error during load test");
            assertEquals(200, code,
                    "Expected 200 OK for each POST request, got: " + code);
        }

        assertTrue(totalMs <= 10_000,
                "100 requests completed in " + totalMs + " ms, which exceeds 10 000 ms");
    }

    @Test
    @DisplayName("TK-44: All successful endpoints return Content-Type: application/json")
    void tk44_responseContentTypeIsJson() {
        int sellerId = randomSellerId();
        String id = createItem(buildItemBody(sellerId, "Контракт API", 5000, 1, 10, 1));

        // POST /api/1/item
        RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(buildItemBody(randomSellerId(), "Тест заголовка", 100)))
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(200)
                .header("Content-Type", containsString("application/json"));

        // GET /api/1/item/{id}
        RestAssured.given()
                .when()
                .get("/api/1/item/" + id)
                .then()
                .statusCode(200)
                .header("Content-Type", containsString("application/json"));

        // GET /api/1/{sellerID}/item
        RestAssured.given()
                .when()
                .get("/api/1/" + sellerId + "/item")
                .then()
                .statusCode(200)
                .header("Content-Type", containsString("application/json"));

        // GET /api/1/statistic/{id}
        RestAssured.given()
                .when()
                .get("/api/1/statistic/" + id)
                .then()
                .statusCode(200)
                .header("Content-Type", containsString("application/json"));
    }

    @Test
    @DisplayName("TK-45: Server never returns 5xx for invalid input on any endpoint")
    void tk45_noServerErrorOnInvalidInput() {
        assertLessThan500(
                RestAssured.given().contentType(ContentType.JSON).body("{}").when().post("/api/1/item").statusCode(),
                "POST {} → /api/1/item");

        assertLessThan500(
                RestAssured.given().when().get("/api/1/item/not-a-uuid").statusCode(),
                "GET /api/1/item/not-a-uuid");

        assertLessThan500(
                RestAssured.given().when().get("/api/1/abc/item").statusCode(),
                "GET /api/1/abc/item");

        assertLessThan500(
                RestAssured.given().when().get("/api/1/statistic/not-a-uuid").statusCode(),
                "GET /api/1/statistic/not-a-uuid");

        assertLessThan500(
                RestAssured.given().when().delete("/api/2/item/not-a-uuid").statusCode(),
                "DELETE /api/2/item/not-a-uuid");
    }

    @Test
    @DisplayName("TK-46: Error responses contain result.message and status fields")
    void tk46_errorResponseBodyStructure() {
        // Trigger 400 — sellerID is a string
        RestAssured.given()
                .contentType(ContentType.JSON)
                .body("{\"sellerID\":\"abc\",\"name\":\"Test\",\"price\":100}")
                .when()
                .post("/api/1/item")
                .then()
                .statusCode(400)
                .body("result.message", notNullValue())
                .body("status",         notNullValue());

        // Trigger 404 — non-existent item
        RestAssured.given()
                .when()
                .get("/api/1/item/00000000-0000-0000-0000-000000000000")
                .then()
                .statusCode(404)
                .body("result.message", notNullValue())
                .body("status",         notNullValue());
    }

    @Test
    @DisplayName("TK-47: Unsupported HTTP methods return 405 Method Not Allowed")
    void tk47_unsupportedHttpMethods() {
        int putStatus = RestAssured.given()
                .contentType(ContentType.JSON)
                .body("{}")
                .when()
                .put("/api/1/item")
                .statusCode();

        assertEquals(405, putStatus,
                "PUT /api/1/item should return 405 Method Not Allowed, got: " + putStatus);

        String id = createItem(buildItemBody(randomSellerId(), "Метод тест", 100));

        int patchStatus = RestAssured.given()
                .contentType(ContentType.JSON)
                .body("{}")
                .when()
                .patch("/api/1/item/" + id)
                .statusCode();

        assertEquals(405, patchStatus,
                "PATCH /api/1/item/{id} should return 405 Method Not Allowed, got: " + patchStatus);
    }

    private static void assertLessThan500(int statusCode, String context) {
        assertTrue(statusCode < 500,
                context + " returned " + statusCode + "; expected a 4xx response, not a server error");
    }
}
