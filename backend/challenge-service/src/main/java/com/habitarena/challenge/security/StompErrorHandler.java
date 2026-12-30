package com.habitarena.challenge.security;

import com.habitarena.challenge.exception.BusinessException;
import com.habitarena.challenge.exception.ErrorCode;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;

/** Header message của frame ERROR là mã lỗi như ở REST (TOKEN_EXPIRED, NOT_CHALLENGE_MEMBER...), không lộ chi tiết. */
@Component
public class StompErrorHandler extends StompSubProtocolErrorHandler {

    @Override
    protected Message<byte[]> handleInternal(StompHeaderAccessor errorHeaderAccessor, byte[] errorPayload,
                                             Throwable cause, StompHeaderAccessor clientHeaderAccessor) {
        errorHeaderAccessor.setMessage(errorCodeOf(cause).name());
        return MessageBuilder.createMessage(errorPayload, errorHeaderAccessor.getMessageHeaders());
    }

    private static ErrorCode errorCodeOf(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof BusinessException business) {
                return business.getErrorCode();
            }
        }
        return ErrorCode.INTERNAL_ERROR;
    }
}
