package com.thechasingdream.codertest.exception;

import com.thechasingdream.codertest.model.vo.BaseResponse;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unreadableBodyIsParamsError() {
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "malformed json", mock(HttpInputMessage.class));

        BaseResponse<?> response = handler.handleUnreadableBody(ex);

        assertEquals(ErrorCode.PARAMS_ERROR.getCode(), response.getCode());
        assertEquals("请求体格式错误", response.getMessage());
    }

    @Test
    void missingParamIsParamsError() {
        MissingServletRequestParameterException ex =
                new MissingServletRequestParameterException("ids", "String");

        BaseResponse<?> response = handler.handleMissingParam(ex);

        assertEquals(ErrorCode.PARAMS_ERROR.getCode(), response.getCode());
        assertEquals("缺少请求参数: ids", response.getMessage());
    }
}
