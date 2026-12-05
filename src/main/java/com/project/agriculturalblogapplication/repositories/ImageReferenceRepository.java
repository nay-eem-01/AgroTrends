package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.Blog;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface ImageReferenceRepository extends Repository<Blog, Long> {

    @Query("SELECT a.content FROM Answer a WHERE a.question.id = :questionId")
    List<String> answerBodiesForQuestion(Long questionId);

    @Query("SELECT a.content FROM Answer a WHERE a.parentAnswer.id = :answerId")
    List<String> answerBodiesForParent(Long answerId);

    @Query("SELECT c.commentContent FROM Comment c WHERE c.blog.id = :blogId")
    List<String> commentBodiesForBlog(Long blogId);

    @Query("SELECT c.commentContent FROM Comment c WHERE c.parentComment.id = :commentId")
    List<String> commentBodiesForParent(Long commentId);

    // Include hidden and unpublished content, inline HTML, and array-valued references.
    @Query(value = """
            SELECT EXISTS (
                SELECT 1 FROM public.authors r WHERE strpos(to_jsonb(r)::text, :url) > 0
                UNION ALL
                SELECT 1 FROM public.users r WHERE strpos(to_jsonb(r)::text, :url) > 0
                UNION ALL
                SELECT 1 FROM public.blogs r WHERE strpos(to_jsonb(r)::text, :url) > 0
                UNION ALL
                SELECT 1 FROM public.questions r WHERE strpos(to_jsonb(r)::text, :url) > 0
                UNION ALL
                SELECT 1 FROM public.answers r WHERE strpos(to_jsonb(r)::text, :url) > 0
                UNION ALL
                SELECT 1 FROM public.comment r WHERE strpos(to_jsonb(r)::text, :url) > 0
                UNION ALL
                SELECT 1 FROM public.expert_applications r WHERE strpos(to_jsonb(r)::text, :url) > 0
            )
            """, nativeQuery = true)
    boolean isReferenced(String url);
}
