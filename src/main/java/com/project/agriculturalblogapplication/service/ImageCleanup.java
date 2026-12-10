package com.project.agriculturalblogapplication.service;

import com.project.agriculturalblogapplication.repositories.ImageReferenceRepository;
import com.project.agriculturalblogapplication.storage.ImageStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.LinkedHashSet;
import java.util.Set;

/** Removes detached images only after the owning edit commits, and only when no live row still uses them. */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImageCleanup {
    private final ImageStorage storage;
    private final ApplicationEventPublisher events;
    private final ImageReferenceRepository references;

    public record DetachedImages(Set<String> urls) {}

    /** Call before replacing/removing fields; values may be URLs or rich HTML. No client-supplied delete endpoint. */
    public void consider(String... values) {
        Set<String> urls = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null) continue;
            if (storage.isStored(value)) urls.add(value);
            Jsoup.parse(value).select("img[src]").forEach(img -> {
                if (storage.isStored(img.attr("src"))) urls.add(img.attr("src"));
            });
        }
        if (!urls.isEmpty()) events.publishEvent(new DetachedImages(Set.copyOf(urls)));
    }

    public void questionReplies(Long questionId) {
        references.answerBodiesForQuestion(questionId)
                .forEach(this::consider);
    }

    public void blogComments(Long blogId) {
        references.commentBodiesForBlog(blogId)
                .forEach(this::consider);
    }

    public void answerReplies(Long answerId) {
        references.answerBodiesForParent(answerId)
                .forEach(this::consider);
    }

    public void commentReplies(Long commentId) {
        references.commentBodiesForParent(commentId)
                .forEach(this::consider);
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void afterCommit(DetachedImages event) {
        for (String url : event.urls()) {
            if (!storage.isStored(url)) continue;
            try {
                if (!references.isReferenced(url)) storage.delete(url);
            } catch (RuntimeException ex) {
                // The edit has committed. Never report a failed save or log a potentially sensitive URL.
                log.warn("Image cleanup failed for object {}; check references before retrying",
                        url.substring(url.lastIndexOf('/') + 1), ex);
            }
        }
    }
}
