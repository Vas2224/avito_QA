package org.example;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

//ТК-29 – ТК-35: GET /api/1/statistic/{id} и GET /api/2/statistic/{id}.

public class GetStatisticTest extends BaseTest {

    @Test
    @DisplayName("TK-29: Get statistics for existing item — values match creation data")
    void tk29_getStatisticsExistingItem() {
        Map<String, Object> body = buildItemBody(randomSellerId(), "Планшет", 30000, 15, 200, 8);
        String id = createItem(body);

        RestAssured.given()
                .when()
                .get("/api/1/statistic/" + id)
                .then()
                .statusCode(200)
                .body("[0].likes",     equalTo(15))
                .body("[0].viewCount", equalTo(200))
                .body("[0].contacts",  equalTo(8));
    }

    @Test
    @DisplayName("TK-30: [BUG-03] Statistics with all-zero counters — blocked by creation failure")
    void tk30_statisticsZeroCounters() {
        // БАГ-03 блокирует этот тест: createItem() с stats={0,0,0} возвращает 400,
        // поэтому объявление не создаётся и проверить GET /api/1/statistic/{id} невозможно.
        Map<String, Object> body = buildItemBody(randomSellerId(), "Книга", 500, 0, 0, 0);

        int createStatus = RestAssured.given()
                .contentType(io.restassured.http.ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item")
                .statusCode();

        assertEquals(200, createStatus,
                "БАГ-03 (блокирующий): POST /api/1/item с stats={likes:0, viewCount:0, contacts:0} вернул "
                + createStatus + " вместо 200.\n"
                + "Тест ТК-30 не может быть выполнен: объявление с нулевой статистикой не создаётся.\n"
                + "Ожидаемое поведение: 0 — допустимое значение; статистика должна возвращаться как {likes:0, viewCount:0, contacts:0}.\n"
                + "Severity: Major. Заблокированы ТК-02, ТК-04, ТК-30.");
    }

    @Test
    @DisplayName("TK-31: GET statistics is idempotent — three requests return identical responses")
    void tk31_statisticsIdempotent() {
        String id = createItem(buildItemBody(randomSellerId(), "Монитор", 25000, 3, 30, 2));

        Response r1 = RestAssured.given().when().get("/api/1/statistic/" + id);
        Response r2 = RestAssured.given().when().get("/api/1/statistic/" + id);
        Response r3 = RestAssured.given().when().get("/api/1/statistic/" + id);

        r1.then().statusCode(200);
        r2.then().statusCode(200);
        r3.then().statusCode(200);

        assertEquals(r1.body().asString(), r2.body().asString(),
                "1st and 2nd statistic responses must be identical");
        assertEquals(r2.body().asString(), r3.body().asString(),
                "2nd and 3rd statistic responses must be identical");
    }

    @Test
    @DisplayName("TK-32: v1 and v2 statistic endpoints return identical data for the same item")
    void tk32_statisticsV1EqualsV2() {
        String id = createItem(buildItemBody(randomSellerId(), "Принтер", 12000, 2, 20, 1));

        Response v1 = RestAssured.given().when().get("/api/1/statistic/" + id);
        Response v2 = RestAssured.given().when().get("/api/2/statistic/" + id);

        v1.then().statusCode(200);
        v2.then().statusCode(200);

        assertEquals(v1.body().asString(), v2.body().asString(),
                "GET /api/1/statistic/{id} and GET /api/2/statistic/{id} must return identical data");
    }

    @Test
    @DisplayName("TK-33: Get statistics for non-existent item → 404")
    void tk33_statisticsNonExistentItem() {
        RestAssured.given()
                .when()
                .get("/api/1/statistic/00000000-0000-0000-0000-000000000000")
                .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("TK-34: Get statistics with invalid id format (not UUID) → 400")
    void tk34_statisticsInvalidIdFormat() {
        RestAssured.given()
                .when()
                .get("/api/1/statistic/invalid-id-format")
                .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("TK-35: [BUG] Get statistics for deleted item → expected 404, API returns 200")
    void tk35_statisticsDeletedItem() {
        String id = createItem(buildItemBody(randomSellerId(), "Камера", 45000, 5, 50, 3));

        RestAssured.given()
                .when()
                .delete("/api/2/item/" + id)
                .then()
                .statusCode(200);

        int statusCode = RestAssured.given()
                .when()
                .get("/api/1/statistic/" + id)
                .statusCode();

        assertEquals(404, statusCode,
                "БАГ: GET /api/1/statistic/{id} после удаления объявления вернул " + statusCode + " вместо 404.\n"
                + "Ожидаемое поведение: статистика удалённого объявления должна быть недоступна.\n"
                + "Фактическое поведение: DELETE удаляет объявление, но статистика остаётся доступной по /api/1/statistic/{id}.\n"
                + "Severity: Major. Тот же баг подтверждён в ТК-37 (DeleteItemTest). Неконсистентное удаление данных.");
    }
}
