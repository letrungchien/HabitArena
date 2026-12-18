package com.habitarena.habit.dto.response;

import com.habitarena.habit.entity.Category;

/** Danh mục thói quen (openapi: Category). */
public record CategoryResponse(Long id, String name, String slug, String icon, boolean active) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getSlug(),
                category.getIcon(), category.isActive());
    }
}
