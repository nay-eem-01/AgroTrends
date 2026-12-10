package com.project.agriculturalblogapplication.entities;

import com.project.agriculturalblogapplication.model.GuideFields;
import com.project.agriculturalblogapplication.model.AuditModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "grow_guide_revision", uniqueConstraints = @UniqueConstraint(columnNames = {"guide_id", "version"}))
@Getter
@Setter
@NoArgsConstructor
public class GrowGuideRevision extends AuditModel<String> {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guide_id", nullable = false)
    private GrowGuide guide;

    @Column(nullable = false)
    private int version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private GuideFields fields;

    @Column(nullable = false, columnDefinition = "text")
    private String searchText;

    private Instant withdrawnAt;
}
