package com.project.agriculturalblogapplication.entities;

import com.project.agriculturalblogapplication.model.GuideDraftContent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "guide", schema = "grow_guides")
@Getter
@Setter
@NoArgsConstructor
public class GrowGuide {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String slug;

    private Long publishedRevisionId;

    @Column(nullable = false)
    private long draftVersion = 1;

    @JdbcTypeCode(SqlTypes.JSON)
    private GuideDraftContent draft;
}
