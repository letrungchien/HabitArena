package com.habitarena.habit.support;

import com.habitarena.habit.service.CategoryService;
import com.habitarena.habit.service.CheckInService;
import com.habitarena.habit.service.HabitService;
import com.habitarena.habit.service.SessionService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Profile test không có database: thay các service cần repository JPA bằng mock.
 * Thêm service mới có dùng repository thì khai báo ở đây, không phải sửa từng lớp test.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@MockitoBean(types = {CategoryService.class, CheckInService.class, HabitService.class, SessionService.class})
public @interface MockDatabaseServices {
}
