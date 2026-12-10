package com.project.agriculturalblogapplication.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.project.agriculturalblogapplication.util.SafeHtml;
import com.project.agriculturalblogapplication.constatnt.AppTables.CategoryTable;
import com.project.agriculturalblogapplication.constatnt.AppTables.QuestionTable;
import com.project.agriculturalblogapplication.constatnt.AppTables.TagTable;
import com.project.agriculturalblogapplication.constatnt.AppTables.VoteTable;
import com.project.agriculturalblogapplication.constatnt.AppTables.UserTable;
import com.project.agriculturalblogapplication.model.AuditModel;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = QuestionTable.NAME)
public class Question extends AuditModel<String> {

    @Column(name = QuestionTable.TITLE)
    private String title;

    @Column(name = QuestionTable.CONTENT, length = 5000)
    private String content;

    @ManyToOne
    @JoinColumn(name = UserTable.USER_ID)
    private User user;

    /** The topic; required for new questions, null only on questions asked before topics existed. */
    @ManyToOne
    @JoinColumn(name = CategoryTable.CATEGORY_ID)
    private Category category;

    // Eager for the same reason as Blog.tags: at most five, shown on every response.
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = QuestionTable.QUESTION_TAGS,
            joinColumns = @JoinColumn(name = QuestionTable.QUESTION_ID),
            inverseJoinColumns = @JoinColumn(name = TagTable.TAG_ID))
    private Set<Tag> tags = new LinkedHashSet<>();

    /** Up to four photo URLs from POST /api/images, kept in one array column. */
    // The default fills rows that existed before photos, so the list is never null.
    @JdbcTypeCode(SqlTypes.ARRAY)
    @ColumnDefault("'{}'")
    @Column(name = QuestionTable.IMAGE_URLS, nullable = false)
    private List<String> imageUrls = new ArrayList<>();

    /** The answer the asker marked as solving it; cleared by the database when that answer is deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = QuestionTable.ACCEPTED_ANSWER_ID)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Answer acceptedAnswer;

    /** The accepted answer's id while it is not hidden; read with the question, so no lazy load is needed. */
    @Formula("(select a.id from answers a where a.id = accepted_answer_id and a.hidden = false)")
    private Long visibleAcceptedAnswerId;

    /** Direct answers, not replies to answers; computed by the database so it can never drift. */
    @Formula("(select count(*) from answers a where a.question_id = id and a.answer_id is null and a.hidden = false)")
    private long answerCount;

    /** Upvotes minus downvotes, kept in step by VoteService so lists need no count query. */
    // Not updatable: saving an edited post must not write back the score it loaded over a vote cast meanwhile.
    @ColumnDefault("0")
    @Column(name = VoteTable.SCORE, nullable = false, updatable = false)
    private long score;

    /** Once per signed-in user, or per address for visitors, per day; kept by QuestionService like the score. */
    @ColumnDefault("0")
    @Column(name = "view_count", nullable = false, updatable = false)
    private long viewCount;

    /** An answer or expert check is waiting to be e-mailed to the asker (AnswerMailService); written by query only. */
    @ColumnDefault("false")
    @Column(name = "answer_mail_pending", nullable = false, updatable = false)
    private boolean answerMailPending;

    /** When the asker was last e-mailed about this question: at most one mail per hour. */
    @Column(name = "answer_mailed_at", updatable = false)
    private LocalDateTime answerMailedAt;

    /** The immutable public guide step used when this question was asked. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grow_guide_step_id", updatable = false)
    @JsonIgnore
    private GrowGuideStep guideStep;

    @Embedded
    private AgriMetadata agri = new AgriMetadata();

    /** Set while enough reports about it await a moderator (roadmap 8.5): invisible to everyone, frozen. */
    @ColumnDefault("false")
    @Column(name = "hidden", nullable = false)
    private boolean hidden;

    /** Stored HTML is always safe, whichever endpoint wrote it. */
    @PrePersist
    @PreUpdate
    void sanitize() {
        content = SafeHtml.clean(content);
    }
}
