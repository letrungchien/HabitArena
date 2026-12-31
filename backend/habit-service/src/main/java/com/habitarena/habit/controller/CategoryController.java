package com.habitarena.habit.controller;

import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.dto.response.ApiResponse;
import com.habitarena.habit.dto.response.CategoryResponse;
import com.habitarena.habit.service.CategoryService;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** GET /api/v1/categories: danh mục đang hoạt động để chọn khi tạo thói quen (openapi tag Categories). */
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ApiResponse<List<CategoryResponse>> listCategories() {
        return ApiResponse.of(categoryService.listActive(), MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
