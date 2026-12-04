package com.project.agriculturalblogapplication.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class GrowGuideCatalog implements ApplicationRunner {

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        // Serialize the additive patch when two application instances start against the same database.
        jdbc.execute("SELECT pg_advisory_xact_lock(60420261204)");
        new ResourceDatabasePopulator(new ClassPathResource("grow-guides/schema.sql")).execute(dataSource);
        String catalog = new ClassPathResource("grow-guides/catalog.json").getContentAsString(StandardCharsets.UTF_8);
        jdbc.update("""
                INSERT INTO grow_guide_revisions (slug, version, title, category, summary, content, published_at)
                SELECT slug, version, title, category, summary, content, now()
                FROM jsonb_to_recordset(CAST(? AS jsonb)) AS seed(
                    slug text, version integer, title text, category text, summary text, content jsonb)
                ON CONFLICT (slug, version) DO NOTHING
                """, catalog);
    }
}
