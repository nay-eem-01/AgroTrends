package com.project.agriculturalblogapplication.entities;

import com.project.agriculturalblogapplication.model.AuditModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "grow_plan",
        uniqueConstraints = @UniqueConstraint(columnNames = {"owner_id", "request_key"}),
        indexes = @Index(columnList = "owner_id, id"))
@Getter
@Setter
@NoArgsConstructor
public class GrowPlan extends AuditModel<String> {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "revision_id", nullable = false)
    private GrowGuideRevision revision;

    @Column(nullable = false)
    private UUID requestKey;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<Long> importedSteps;

    @Column(nullable = false, length = 120)
    private String name;
}
