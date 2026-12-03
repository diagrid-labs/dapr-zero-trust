package io.diagrid.dapr;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Date;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/**
 * Jackson 2 (Spring Boot 3) wrote a java.util.Date in UTC as 2023-10-31T18:13:55.571+00:00.
 * Jackson 3 (Spring Boot 4) writes it as 2023-10-31T18:13:55.571Z. This keeps the old format for
 * the HTTP responses and the WebSocket events.
 */
@Configuration
public class JacksonConfig {

  private static final DateTimeFormatter DATE_WITH_OFFSET =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSxxx").withZone(ZoneOffset.UTC);

  @Bean
  JsonMapperBuilderCustomizer dateWithColonOffset() {
    SimpleModule module = new SimpleModule("date-with-colon-offset");
    module.addSerializer(Date.class, new ValueSerializer<Date>() {
      @Override
      public void serialize(Date value, JsonGenerator gen, SerializationContext ctxt) {
        gen.writeString(DATE_WITH_OFFSET.format(value.toInstant()));
      }
    });
    return builder -> builder.addModule(module);
  }
}
