package com.habitarena.challenge.event;

/** Message đọc được nhưng thiếu dữ liệu bắt buộc. Thử lại cũng vô ích nên consumer ghi log lỗi rồi bỏ qua. */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }
}
