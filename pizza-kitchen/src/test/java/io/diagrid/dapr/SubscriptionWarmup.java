package io.diagrid.dapr;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.awaitility.Awaitility;

/**
 * pubsub.in-memory is not durable: a message published before daprd has activated the subscription
 * to the app is dropped. Tests call {@link #awaitSubscription} first, so they only start publishing
 * once a probe event has made the full trip through daprd to POST /events.
 */
final class SubscriptionWarmup {

    private SubscriptionWarmup() {
    }

    static void awaitSubscription(RawEventsFilter rawEvents, SubscriptionsRestController subscriptions)
            throws Exception {
        HttpClient http = HttpClient.newHttpClient();
        HttpRequest probe = HttpRequest.newBuilder()
                .uri(URI.create(System.getProperty("dapr.http.endpoint") + "/v1.0/publish/pubsub/topic"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"probe\":true}"))
                .build();
        // Republish until one arrives: a probe sent before the subscription is active is lost.
        Awaitility.await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(500)).until(() -> {
            http.send(probe, HttpResponse.BodyHandlers.discarding());
            return !rawEvents.getBodies().isEmpty();
        });
        // Let probes that are still in flight arrive, then leave no trace for the test.
        Thread.sleep(1000);
        rawEvents.getBodies().clear();
        subscriptions.getAllEvents().clear();
    }
}
