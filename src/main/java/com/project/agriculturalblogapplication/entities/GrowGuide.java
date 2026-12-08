package com.project.agriculturalblogapplication.entities;

import com.project.agriculturalblogapplication.model.GuideDraftContent;
import com.project.agriculturalblogapplication.model.AuditModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "grow_guide")
@Getter
@Setter
@NoArgsConstructor
public class GrowGuide extends AuditModel<String> {

    @Column(nullable = false, unique = true, length = 100)
    private String slug;

    @Column(nullable = false, length = 120)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "published_revision_id")
    private GrowGuideRevision publishedRevision;

    private Instant deletedAt;

    @Column(nullable = false)
    private long draftVersion = 1;

    @JdbcTypeCode(SqlTypes.JSON)
    private GuideDraftContent draft;
}
