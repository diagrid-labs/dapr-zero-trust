package io.diagrid.dapr;

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.with;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.awaitility.Awaitility;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.wiremock.integrations.testcontainers.WireMockContainer;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;

/**
 * Pins what the store sends to the kitchen and delivery services (PUT /prepare and PUT /deliver),
 * and what its POST /events handler does with a CloudEvent as Dapr delivers it. The store sends
 * the calls to a WireMock container, which records the request bodies.
 */
@SpringBootTest(classes = PizzaStoreAppTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
public class PizzaStoreWireFormatTest {

    private static final String ORDER_ID = "order-wire-1";

    // The order as the UI posts it to POST /order.
    private static final String ORDER_FROM_UI = """
            {"id":"order-wire-1","customer":{"name":"alice","email":"alice@email.com"},
             "items":[{"type":"vegetarian","amount":2}],
             "orderDate":"2023-10-31T18:13:55.571+00:00","status":"placed"}""";

    // An order-ready event in the shape daprd delivers to the subscription route when the kitchen
    // publishes it: orderDate is epoch millis (written by the SDK), and the envelope has time.
    private static final String ORDER_READY_CLOUD_EVENT = """
            {"data":{"type":"order-ready","service":"kitchen","message":"Your pizza is ready and waiting to be delivered.",
              "order":{"id":"order-wire-1","customer":{"name":"alice","email":"alice@email.com"},
                       "items":[{"type":"vegetarian","amount":2}],"orderDate":1698776035571,"status":"placed"}},
             "datacontenttype":"application/json","id":"4f5b2c1e-8a0d-4a52-9d6e-6f2f7d1f6c11",
             "pubsubname":"pubsub","source":"kitchen-service","specversion":"1.0",
             "time":"2023-10-31T18:14:02Z","topic":"topic","type":"com.dapr.event.sent",
             "traceid":"00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01",
             "traceparent":"00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01","tracestate":""}""";

    @LocalServerPort
    private int port;

    @Autowired
    private WireMockContainer wireMock;

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    public void setUp() throws Exception {
        RestAssured.port = port;
        send(HttpRequest.newBuilder(URI.create(wireMock.getBaseUrl() + "/__admin/requests")).DELETE().build());
    }

    @Test
    public void storeSendsOrderToKitchenInTheOldFormat() throws Exception {
        with().body(ORDER_FROM_UI).contentType(ContentType.JSON)
                .when().post("/order").then().statusCode(200);

        String body = awaitBody("kitchen-service", "/prepare");
        JSONAssert.assertEquals(resource("expected-prepare-body.json"), body, JSONCompareMode.STRICT);
    }

    @Test
    public void eventsHandlerAcceptsCloudEventAndSendsOrderToDelivery() throws Exception {
        given().body(ORDER_READY_CLOUD_EVENT).contentType("application/cloudevents+json")
                .when().post("/events").then().statusCode(200);

        // The handler's effects: the order goes to the delivery service, and is stored as in delivery
        String body = awaitBody("delivery-service", "/deliver");
        JSONAssert.assertEquals(resource("expected-deliver-body.json"), body, JSONCompareMode.STRICT);
        awaitBody("nonexisting-service", "/deliver");

        Awaitility.await().dontCatchUncaughtExceptions().atMost(Duration.ofSeconds(20)).until(
                () -> given().when().get("/order").asString().contains("\"status\":\"delivery\""));
        assertThat(given().when().get("/order").then().statusCode(200).extract().asString()).contains(ORDER_ID);
    }

    /** Waits for a request to the app id and path in WireMock and returns its body. */
    private String awaitBody(String appId, String path) {
        return Awaitility.await().dontCatchUncaughtExceptions().atMost(Duration.ofSeconds(20))
                .until(() -> bodiesFor(appId, path), list -> !list.isEmpty()).get(0);
    }

    private List<String> bodiesFor(String appId, String path) throws Exception {
        String json = send(HttpRequest.newBuilder(URI.create(wireMock.getBaseUrl() + "/__admin/requests")).GET().build());
        JSONArray requests = new JSONObject(json).getJSONArray("requests");
        List<String> bodies = new ArrayList<>();
        for (int i = 0; i < requests.length(); i++) {
            JSONObject request = requests.getJSONObject(i).getJSONObject("request");
            if (request.getString("method").equals("PUT") && request.getString("url").equals(path)
                    && appId.equalsIgnoreCase(headerOf(request, "dapr-app-id"))
                    && request.getString("body").contains(ORDER_ID)) {
                bodies.add(request.getString("body"));
            }
        }
        return bodies;
    }

    private static String headerOf(JSONObject request, String name) throws Exception {
        JSONObject headers = request.getJSONObject("headers");
        for (java.util.Iterator<String> keys = headers.keys(); keys.hasNext();) {
            String key = keys.next();
            if (key.equalsIgnoreCase(name)) {
                return headers.getString(key);
            }
        }
        return null;
    }

    private String send(HttpRequest request) throws IOException, InterruptedException {
        return http.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    private static String resource(String name) throws IOException {
        try (var in = PizzaStoreWireFormatTest.class.getResourceAsStream("/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
