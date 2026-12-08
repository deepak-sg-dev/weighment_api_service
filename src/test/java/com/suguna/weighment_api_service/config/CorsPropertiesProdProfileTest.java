package com.suguna.weighment_api_service.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertiesPropertySource;

class CorsPropertiesProdProfileTest {

    @Test
    void prodProfile_allowsOnlyConfiguredWebOrigin() throws IOException {
        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(new PropertiesPropertySource("prod", load("/application-prod.properties")));
        sources.addLast(new PropertiesPropertySource("base", load("/application.properties")));

        CorsProperties cors = new Binder(ConfigurationPropertySources.from(sources))
                .bind("app.api.cors", Bindable.of(CorsProperties.class))
                .orElseThrow(() -> new IllegalStateException("app.api.cors was not bound"));

        assertEquals(List.of("https://suguna-weight-machine.dotworld.tech"), cors.getAllowedOrigins());
        assertTrue(cors.getAllowedOriginPatterns().isEmpty());
        assertTrue(cors.isAllowCredentials());
    }

    private static Properties load(String classpathResource) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = CorsPropertiesProdProfileTest.class.getResourceAsStream(classpathResource)) {
            if (in == null) {
                throw new IOException("Missing " + classpathResource);
            }
            properties.load(in);
        }
        return properties;
    }
}
