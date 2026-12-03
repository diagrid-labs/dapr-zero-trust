package io.diagrid.dapr;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.wiremock.integrations.testcontainers.WireMockContainer;



@SpringBootApplication
public class PizzaStoreAppTest {
    public static void main(String[] args) {
        SpringApplication.from(PizzaStore::main)
                .with(AppTestConfiguration.class)
                .run(args);
    }

    @Import(DaprTestContainersConfig.class)
    static class AppTestConfiguration {

        // Bumped by hand: Dependabot does not see image tags in Java code.
        @Bean
        WireMockContainer wireMockContainer() {
            return new WireMockContainer("wiremock/wiremock:3.1.0")
                    .withMappingFromResource("kitchen", "kitchen-service-stubs.json")
                    .withMappingFromResource("delivery", "delivery-service-stubs.json");
        }

        // Spring Boot 4 no longer injects a DynamicPropertyRegistry into @Bean methods
        @Bean
        DynamicPropertyRegistrar wireMockProperties(WireMockContainer container) {
            return properties -> properties.add("DAPR_HTTP_ENDPOINT", container::getBaseUrl);
        }
    }

}
