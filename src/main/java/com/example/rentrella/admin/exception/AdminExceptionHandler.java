package com.example.rentrella.admin.exception;

import com.example.rentrella.auth.exception.ApiErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;

@RestControllerAdvice
public class AdminExceptionHandler {

    @ExceptionHandler(AdminException.class)
    public ResponseEntity<ApiErrorResponse> handleAdminException(AdminException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ApiErrorResponse(LocalDateTime.now(), exception.getStatus().value(),
                        exception.getStatus().getReasonPhrase(), exception.getMessage()));
    }
}
