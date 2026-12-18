package com.habitarena.habit.service;

import com.habitarena.habit.dto.response.CategoryResponse;
import com.habitarena.habit.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Đọc danh mục thói quen chuẩn. Cache Redis được thêm ở T032. */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listActive() {
        return categoryRepository.findByActiveTrueOrderById().stream().map(CategoryResponse::from).toList();
    }
}
