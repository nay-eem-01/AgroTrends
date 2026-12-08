package com.project.agriculturalblogapplication.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.agriculturalblogapplication.model.request.CreateGrowGuideRequest;
import com.project.agriculturalblogapplication.service.GrowGuideService;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class GrowGuideCatalogLoader {

    private final GrowGuideService guides;
    private final ObjectMapper json;
    private final Validator validator;

    @EventListener(ApplicationReadyEvent.class)
    public void load() {
        guides.seedCatalog(this::readCatalog);
    }

    private List<CreateGrowGuideRequest> readCatalog() {
        var resource = new ClassPathResource("grow-guides/catalog.json");
        try (var input = resource.getInputStream()) {
            List<CreateGrowGuideRequest> catalog = json.readValue(input, new TypeReference<>() {});
            for (var entry : catalog) {
                var violations = validator.validate(entry);
                if (!violations.isEmpty()) {
                    throw new IllegalStateException("Invalid bundled grow guide: " + entry.getSlug() + " (" +
                            violations.iterator().next().getPropertyPath() + ")");
                }
            }
            return catalog;
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read the bundled grow guide catalog.", ex);
        }
    }
}
