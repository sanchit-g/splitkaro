package com.splitter.infrastructure.persistence.group;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.group.Membership;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** How a group is stored. Kept apart from the domain {@link Group} so JPA never leaks upwards. */
@Entity
@Table(name = "user_groups")
class GroupEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true)
    private final List<MembershipEntity> members = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected GroupEntity() {
        // for JPA
    }

    static GroupEntity from(GroupName name, UserId creator) {
        GroupEntity entity = new GroupEntity();
        entity.name = name.value();
        entity.createdBy = creator.value();
        return entity;
    }

    Long id() {
        return id;
    }

    void rename(GroupName newName) {
        this.name = newName.value();
    }

    void addMember(UserId user, Instant at) {
        members.add(new MembershipEntity(this, user, at));
    }

    void removeMembersNotIn(List<UserId> keep) {
        members.removeIf(member -> !keep.contains(member.user()));
    }

    List<UserId> memberIds() {
        return members.stream().map(MembershipEntity::user).toList();
    }

    Group toDomain() {
        List<Membership> memberships = members.stream()
                .map(MembershipEntity::toDomain)
                .sorted(Comparator.comparing(Membership::joinedAt)
                        .thenComparing(membership -> membership.user().value()))
                .toList();
        return new Group(GroupId.of(id), GroupName.of(name), UserId.of(createdBy), memberships);
    }

    @PrePersist
    void onInsert() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
