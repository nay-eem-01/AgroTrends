package com.project.agriculturalblogapplication.config;

import lombok.RequiredArgsConstructor;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/** Runs after Hibernate has initialized the legacy users table. Only the Guides schema is managed here. */
@Component
@DependsOn("entityManagerFactory")
@RequiredArgsConstructor
public class GrowGuideCatalog implements InitializingBean {

    private final DataSource dataSource;

    @Override
    public void afterPropertiesSet() {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas("grow_guides")
                .locations("classpath:db/grow-guides")
                .cleanDisabled(true)
                .load()
                .migrate();
    }
}
