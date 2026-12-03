package io.diagrid.dapr;

import static io.restassured.RestAssured.with;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.awaitility.Awaitility;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.junit.jupiter.Testcontainers;

import io.restassured.http.ContentType;

/** Pins the HTTP response and the published event payloads of the kitchen service. */
@SpringBootTest(classes = PizzaKitchenAppTest.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@Testcontainers
public class PizzaKitchenCharacterizationTest {

    private static final String ORDER = """
            {"id":"order-1","items":[{"type":"pepperoni","amount":1}],"orderDate":"2023-10-31T18:13:55.571+00:00"}""";

    @Autowired
    private RawEventsFilter rawEvents;

    // Shares the Spring context with the other test class, so leave no events behind for it.
    @Autowired
    private SubscriptionsRestController subscriptions;

    @BeforeEach
    @AfterEach
    void clearEvents() {
        rawEvents.getBodies().clear();
        subscriptions.getAllEvents().clear();
    }

    @Test
    public void prepareReturnsEmpty200AndPublishesEventPayloads() throws Exception {
        SubscriptionWarmup.awaitSubscription(rawEvents, subscriptions);
        String body = with().body(ORDER).contentType(ContentType.JSON)
                .when().request("PUT", "/prepare")
                .then().assertThat().statusCode(200)
                .extract().asString();
        assertThat(body).isEmpty();

        Awaitility.await().atMost(Duration.ofSeconds(30)).until(() -> rawEvents.getBodies().size() >= 2);

        List<String> bodies = rawEvents.getBodies();
        JSONAssert.assertEquals("""
                {"type":"order-in-preparation","service":"kitchen","message":"The order is now in the kitchen.",
                 "order":{"id":"order-1","items":[{"type":"pepperoni","amount":1}],"orderDate":1698776035571}}
                """, new JSONObject(bodies.get(0)).get("data").toString(), JSONCompareMode.STRICT);
        JSONAssert.assertEquals("""
                {"type":"order-ready","service":"kitchen","message":"Your pizza is ready and waiting to be delivered.",
                 "order":{"id":"order-1","items":[{"type":"pepperoni","amount":1}],"orderDate":1698776035571}}
                """, new JSONObject(bodies.get(1)).get("data").toString(), JSONCompareMode.STRICT);
    }
}
