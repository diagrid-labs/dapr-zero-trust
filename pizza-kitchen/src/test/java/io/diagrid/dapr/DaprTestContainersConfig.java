package io.diagrid.dapr;

import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import io.dapr.testcontainers.Component;
import io.dapr.testcontainers.DaprContainer;
import io.dapr.testcontainers.DaprContainerConstants;
import io.dapr.testcontainers.Subscription;

/**
 * Runs daprd in a container with an in-memory state store (kvstore) and pub/sub (pubsub), and a
 * subscription that delivers the messages on topic "topic" to POST /events of the app.
 */
@TestConfiguration(proxyBeanMethods = false)
public class DaprTestContainersConfig {

  // Dapr runtime image tag. CI passes DAPR_IMAGE_TAG; the default is the version in the README.
  // Bumped by hand: Dependabot does not see this default. Keep it equal to the README and ci.yml.
  private static final String DAPR_TAG = System.getenv().getOrDefault("DAPR_IMAGE_TAG", "1.19.2");

  @Bean
  @ServiceConnection
  DaprContainer daprContainer() {
    // daprd reaches the app on the host through host.testcontainers.internal
    Testcontainers.exposeHostPorts(8080);

    return new DaprContainer(DockerImageName.parse("daprio/daprd:" + DAPR_TAG)
        .asCompatibleSubstituteFor(DaprContainerConstants.DAPR_RUNTIME_IMAGE_TAG))
        .withPlacementImage(DockerImageName.parse("daprio/placement:" + DAPR_TAG)
            .asCompatibleSubstituteFor(DaprContainerConstants.DAPR_PLACEMENT_IMAGE_TAG))
        .withSchedulerImage(DockerImageName.parse("daprio/scheduler:" + DAPR_TAG)
            .asCompatibleSubstituteFor(DaprContainerConstants.DAPR_SCHEDULER_IMAGE_TAG))
        .withAppName("local-dapr-app")
        .withAppPort(8080)
        .withAppChannelAddress("host.testcontainers.internal")
        .withComponent(new Component("kvstore", "state.in-memory", "v1", Map.of()))
        .withComponent(new Component("pubsub", "pubsub.in-memory", "v1", Map.of()))
        .withSubscription(new Subscription("local", "pubsub", "topic", "/events"));
  }

  /**
   * The services create their own DaprClient with DaprClientBuilder, which reads these system
   * properties. They point it at the daprd container, once that is started.
   */
  @Bean
  DaprClientEndpoints daprClientEndpoints(DaprContainer dapr) {
    System.setProperty("dapr.http.endpoint", dapr.getHttpEndpoint());
    System.setProperty("dapr.grpc.endpoint", dapr.getGrpcEndpoint());
    return new DaprClientEndpoints(dapr.getHttpEndpoint(), dapr.getGrpcEndpoint());
  }

  record DaprClientEndpoints(String http, String grpc) {
  }
}
