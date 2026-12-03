package io.diagrid.dapr;

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.with;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.testcontainers.junit.jupiter.Testcontainers;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;

/** Pins the HTTP status and JSON payloads of the pizza store endpoints. */
@SpringBootTest(classes = PizzaStoreAppTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
public class PizzaStoreCharacterizationTest {

    private static final String ORDER_JSON = """
            {"id":"order-1","customer":{"name":"alice","email":"alice@email.com"},
             "items":[{"type":"vegetarian","amount":2}],
             "orderDate":"2023-10-31T18:13:55.571+00:00","status":"placed"}""";

    @LocalServerPort
    private int port;

    @BeforeEach
    public void setUp() {
        RestAssured.port = port;
    }

    @Test
    public void serverInfo() throws Exception {
        String body = given().when().get("/server-info").then().statusCode(200).extract().asString();
        JSONAssert.assertEquals("{\"publicIp\":\"localhost\"}", body, JSONCompareMode.STRICT);
    }

    @Test
    public void placeOrderEchoesOrderAndStoresIt() throws Exception {
        String body = with().body(ORDER_JSON).contentType(ContentType.JSON)
                .when().post("/order")
                .then().statusCode(200).extract().asString();
        JSONAssert.assertEquals(ORDER_JSON, body, JSONCompareMode.STRICT);

        // The order is stored asynchronously in the Dapr state store. The store writes the list with a
        // read-modify-write, so an order thread still running from the previous test class (same
        // Spring context) can overwrite it. In that case the order is posted again.
        for (int attempt = 1; attempt <= 3 && !isStored(Duration.ofSeconds(8)); attempt++) {
            with().body(ORDER_JSON).contentType(ContentType.JSON).when().post("/order").then().statusCode(200);
        }
        assertThat(isStored(Duration.ofSeconds(8))).isTrue();
        String orders = given().when().get("/order").then().statusCode(200).extract().asString();
        JSONAssert.assertEquals("{\"orders\":[" + ORDER_JSON + "]}", orders, JSONCompareMode.STRICT);
    }

    private boolean isStored(Duration wait) {
        try {
            Awaitility.await().atMost(wait).until(
                    () -> given().when().get("/order").then().extract().statusCode() == 200
                            && given().when().get("/order").asString().contains("order-1"));
            return true;
        } catch (org.awaitility.core.ConditionTimeoutException e) {
            return false;
        }
    }

    @Test
    public void placeOrderDefaultsMissingFields() throws Exception {
        String body = with().body("{\"customer\":{\"name\":\"bob\",\"email\":\"bob@email.com\"},\"items\":[{\"type\":\"pepperoni\",\"amount\":1}]}")
                .contentType(ContentType.JSON)
                .when().post("/order")
                .then().statusCode(200).extract().asString();
        org.assertj.core.api.Assertions.assertThat(body).contains("\"status\":\"created\"").contains("\"id\":\"");
        org.assertj.core.api.Assertions.assertThat(body).containsPattern("\"orderDate\":\"\\d{4}-\\d{2}-\\d{2}T");
    }
}
