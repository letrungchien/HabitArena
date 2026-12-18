package com.habitarena.habit.repository;

import com.habitarena.habit.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByActiveTrueOrderById();

    Optional<Category> findByIdAndActiveTrue(Long id);
}
