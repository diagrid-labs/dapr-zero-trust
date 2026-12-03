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

/** Pins the HTTP response and the published event payloads of the delivery service. */
@SpringBootTest(classes = PizzaDeliveryAppTest.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@Testcontainers
public class PizzaDeliveryCharacterizationTest {

    private static final String ORDER_JSON = """
            {"id":"order-1","items":[{"type":"pepperoni","amount":1}],"orderDate":"2023-10-31T18:13:55.571+00:00"}""";

    // Dapr publishes the Date as epoch milliseconds
    private static final String EVENT_ORDER = """
            {"id":"order-1","items":[{"type":"pepperoni","amount":1}],"orderDate":1698776035571}""";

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
    public void deliverReturnsEmpty200AndPublishesEventPayloads() throws Exception {
        SubscriptionWarmup.awaitSubscription(rawEvents, subscriptions);
        String body = with().body(ORDER_JSON).contentType(ContentType.JSON)
                .when().request("PUT", "/deliver")
                .then().assertThat().statusCode(200)
                .extract().asString();
        assertThat(body).isEmpty();

        Awaitility.await().atMost(Duration.ofSeconds(30)).until(() -> rawEvents.getBodies().size() >= 4);

        List<String> bodies = rawEvents.getBodies();
        String[][] expected = {
                {"order-on-its-way", "The order is on its way to your address."},
                {"order-on-its-way", "The order is 1 mile away."},
                {"order-on-its-way", "The order is 0.5 miles away."},
                {"order-completed", "Your order has been delivered."}};
        for (int i = 0; i < expected.length; i++) {
            JSONAssert.assertEquals("{\"type\":\"" + expected[i][0] + "\",\"service\":\"delivery\",\"message\":\""
                    + expected[i][1] + "\",\"order\":" + EVENT_ORDER + "}",
                    new JSONObject(bodies.get(i)).get("data").toString(), JSONCompareMode.STRICT);
        }
    }
}
