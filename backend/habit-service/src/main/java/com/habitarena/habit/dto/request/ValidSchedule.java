package com.habitarena.habit.dto.request;

import com.habitarena.habit.entity.FrequencyType;
import com.habitarena.habit.entity.Weekday;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Các quy tắc liên quan nhiều trường của lịch lặp: endDate >= startDate, và DAILY phải đủ 7 ngày.
 * Lỗi được gắn vào đúng trường (schedule.endDate, schedule.daysOfWeek) để UI hiện dưới ô nhập.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidSchedule.Validator.class)
public @interface ValidSchedule {

    String message() default "Lịch lặp không hợp lệ.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidSchedule, ScheduleRequest> {

        @Override
        public boolean isValid(ScheduleRequest schedule, ConstraintValidatorContext context) {
            // Trường bị thiếu đã có @NotNull/@NotEmpty báo riêng
            boolean valid = true;
            context.disableDefaultConstraintViolation();
            if (schedule.startDate() != null && schedule.endDate() != null
                    && schedule.endDate().isBefore(schedule.startDate())) {
                report(context, "endDate", "Ngày kết thúc phải từ ngày bắt đầu trở đi.");
                valid = false;
            }
            if (schedule.frequencyType() == FrequencyType.DAILY && schedule.daysOfWeek() != null
                    && !schedule.daysOfWeek().isEmpty()
                    && schedule.daysOfWeek().size() != Weekday.values().length) {
                report(context, "daysOfWeek", "Lịch hằng ngày phải gồm đủ 7 ngày trong tuần.");
                valid = false;
            }
            return valid;
        }

        private static void report(ConstraintValidatorContext context, String field, String message) {
            context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
        }
    }
}
