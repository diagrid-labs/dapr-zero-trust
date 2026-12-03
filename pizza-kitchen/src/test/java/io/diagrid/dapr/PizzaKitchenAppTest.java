package io.diagrid.dapr;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(DaprTestContainersConfig.class)
public class PizzaKitchenAppTest {
    public static void main(String[] args) {
        SpringApplication.from(PizzaKitchen::main)
                .with(DaprTestContainersConfig.class)
                .run(args);
    }
}
