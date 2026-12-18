package com.splitter.infrastructure.persistence.activity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/**
 * How an activity entry is stored. {@link Immutable}: Hibernate never issues an UPDATE for
 * it, which is the code-level half of "insert-only"; having no update or delete method on
 * the port is the other half.
 */
@Entity
@Immutable
@Table(name = "activity")
class ActivityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "type", nullable = false, length = 32)
    private String type;

    @Column(name = "subject_id")
    private Long subjectId;

    /** Already-serialised JSON; {@link ActivityJsonMapper} owns its shape. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details", nullable = false)
    private String details;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ActivityEntity() {
        // for JPA
    }

    ActivityEntity(long groupId, long actorId, String type, Long subjectId, String details, Instant createdAt) {
        this.groupId = groupId;
        this.actorId = actorId;
        this.type = type;
        this.subjectId = subjectId;
        this.details = details;
        this.createdAt = createdAt;
    }

    Long id() {
        return id;
    }

    long groupId() {
        return groupId;
    }

    long actorId() {
        return actorId;
    }

    String type() {
        return type;
    }

    Long subjectId() {
        return subjectId;
    }

    String details() {
        return details;
    }

    Instant createdAt() {
        return createdAt;
    }
}
