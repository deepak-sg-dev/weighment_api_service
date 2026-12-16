package com.suguna.weighment_api_service.config;

import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import java.util.Map;
import java.util.Objects;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
@ConditionalOnOfflineEnabled
@EnableJpaRepositories(
        basePackages = "com.suguna.weighment_api_service.offline.repository",
        entityManagerFactoryRef = "offlineEntityManagerFactory",
        transactionManagerRef = "offlineTransactionManager"
)
public class PostgresConfig {

    @Bean
    @ConfigurationProperties("offline.datasource")
    public DataSourceProperties offlineDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    public DataSource offlineDataSource() {
        return offlineDataSourceProperties()
                .initializeDataSourceBuilder()
                .build();
    }

    @Bean
    public LocalContainerEntityManagerFactoryBean offlineEntityManagerFactory(
            EntityManagerFactoryBuilder builder) {
        return builder
                .dataSource(offlineDataSource())
                .packages("com.suguna.weighment_api_service.offline.entity")
                .persistenceUnit("offline")
                .properties(Map.of(
                        "hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect",
                        "hibernate.hbm2ddl.auto", "none"))
                .build();
    }

    @Bean
    public PlatformTransactionManager offlineTransactionManager(
            @Qualifier("offlineEntityManagerFactory") LocalContainerEntityManagerFactoryBean entityManagerFactory) {
        return new JpaTransactionManager(Objects.requireNonNull(entityManagerFactory.getObject()));
    }
}
