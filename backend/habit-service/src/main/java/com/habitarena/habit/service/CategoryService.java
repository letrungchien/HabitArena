package com.habitarena.habit.service;

import com.habitarena.habit.config.CacheConfig;
import com.habitarena.habit.dto.response.CategoryResponse;
import com.habitarena.habit.repository.CategoryRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Đọc danh mục thói quen chuẩn. Danh sách ít thay đổi nên được cache trên Redis. */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Cacheable(cacheNames = CacheConfig.CATEGORIES, key = CacheConfig.ACTIVE_KEY)
    @Transactional(readOnly = true)
    public List<CategoryResponse> listActive() {
        return categoryRepository.findByActiveTrueOrderById().stream().map(CategoryResponse::from).toList();
    }
}
