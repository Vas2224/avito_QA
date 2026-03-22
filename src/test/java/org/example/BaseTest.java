package org.example;

import groovy.json.JsonOutput;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeAll;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BaseTest {

    protected static final String BASE_URL = "https://qa-internship.avito.com";
    private static final Pattern UUID_IN_STATUS =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    @BeforeAll
    static void setup() {
        RestAssured.baseURI = BASE_URL;
    }
    protected static int randomSellerId() {
        return ThreadLocalRandom.current().nextInt(111111, 1_000_000);
    }
    protected static String toJson(Object obj) {
        return JsonOutput.toJson(obj);
    }
    protected static Map<String, Object> buildItemBody(int sellerId, String name, int price) {
        return buildItemBody(sellerId, name, price, 1, 1, 1);
    }
    protected static Map<String, Object> buildItemBody(int sellerId, String name, int price,
                                                       int likes, int viewCount, int contacts) {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerID", sellerId);
        body.put("name", name);
        body.put("price", price);
        Map<String, Object> stats = new HashMap<>();
        stats.put("likes", likes);
        stats.put("viewCount", viewCount);
        stats.put("contacts", contacts);
        body.put("statistics", stats);
        return body;
    }
    protected static String createItem(Map<String, Object> body) {
        Response response = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(toJson(body))
                .when()
                .post("/api/1/item");

        response.then()
                .log().ifError()
                .statusCode(200);

        String status = response.path("status");
        return extractUuid(status);
    }
    protected static String extractUuid(String text) {
        if (text == null) throw new RuntimeException("status field is null in POST response");
        Matcher m = UUID_IN_STATUS.matcher(text);
        if (!m.find()) throw new RuntimeException("No UUID found in POST response status: " + text);
        return m.group();
    }
}
