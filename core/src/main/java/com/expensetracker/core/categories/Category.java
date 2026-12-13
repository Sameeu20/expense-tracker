package com.expensetracker.core.categories;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "categories")
class Category {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CategoryKind kind;

    private String icon;

    private String colour;

    @Column(name = "system_key")
    private String systemKey;

    @Column(nullable = false)
    private boolean archived;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Category() {
    }

    Category(UUID userId, UUID parentId, String name, CategoryKind kind, String icon, String colour,
            String systemKey, int sortOrder, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.parentId = parentId;
        this.name = name;
        this.kind = kind;
        this.icon = icon;
        this.colour = colour;
        this.systemKey = systemKey;
        this.sortOrder = sortOrder;
        this.createdAt = now;
        this.updatedAt = now;
    }

    UUID getId() {
        return id;
    }

    UUID getUserId() {
        return userId;
    }

    UUID getParentId() {
        return parentId;
    }

    String getName() {
        return name;
    }

    CategoryKind getKind() {
        return kind;
    }

    String getIcon() {
        return icon;
    }

    String getColour() {
        return colour;
    }

    String getSystemKey() {
        return systemKey;
    }

    boolean isArchived() {
        return archived;
    }

    int getSortOrder() {
        return sortOrder;
    }

    void update(String name, String icon, String colour, Instant now) {
        this.name = name;
        this.icon = icon;
        this.colour = colour;
        this.updatedAt = now;
    }

    void setArchived(boolean archived, Instant now) {
        this.archived = archived;
        this.updatedAt = now;
    }
}
