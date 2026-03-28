package org.example.knowledgebase.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class KnowledgeBaseException extends RuntimeException {
    private final String code;
    private final HttpStatus status;

    public KnowledgeBaseException(String code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }
}
