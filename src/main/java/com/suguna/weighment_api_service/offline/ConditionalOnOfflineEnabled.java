package com.suguna.weighment_api_service.offline;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * Loads the Postgres pool, entity manager, and offline admin services only when
 * {@code offline.enabled=true}.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnProperty(name = "offline.enabled", havingValue = "true")
public @interface ConditionalOnOfflineEnabled {
}
