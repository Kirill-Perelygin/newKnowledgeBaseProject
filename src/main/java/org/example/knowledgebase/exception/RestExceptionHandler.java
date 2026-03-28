package org.example.knowledgebase.exception;

import lombok.extern.slf4j.Slf4j;
import org.example.knowledgebase.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(KnowledgeBaseException.class)
    public ResponseEntity<ErrorResponse> handleKnowledgeBase(KnowledgeBaseException ex) {
        return ResponseEntity
                .status(ex.getStatus())
                .body(new ErrorResponse(new ErrorResponse.ErrorBody(ex.getCode(), ex.getMessage())));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(new ErrorResponse.ErrorBody(
                        "INTERNAL_ERROR",
                        "Отсутствует обязательный параметр: " + ex.getParameterName())));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(new ErrorResponse.ErrorBody(
                        "INTERNAL_ERROR",
                        "Некорректное значение параметра")));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        log.error("Необработанное исключение при обработке запроса", ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(new ErrorResponse.ErrorBody(
                        "INTERNAL_ERROR",
                        "Внутренняя ошибка сервера")));
    }
}
