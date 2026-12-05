package com.project.agriculturalblogapplication.entities;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "progress", schema = "grow_guides")
@Getter
@Setter
@NoArgsConstructor
public class GrowPlanProgress {

    @EmbeddedId
    private GrowPlanProgressId id;

    @Column(nullable = false)
    private long revisionId;
}
