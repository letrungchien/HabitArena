package com.habitarena.challenge.support;

import com.habitarena.challenge.repository.ProcessedEventRepository;
import com.habitarena.challenge.repository.XpLedgerRepository;
import com.habitarena.challenge.service.XpService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Profile test không có database: thay các bean cần database bằng mock.
 * Thêm bean mới có dùng database thì khai báo ở đây, không phải sửa từng lớp test.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@MockitoBean(types = {XpService.class, ProcessedEventRepository.class, XpLedgerRepository.class})
public @interface MockDatabaseServices {
}
