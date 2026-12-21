package com.fabiomartins.accountguard.auth.api;

import com.fabiomartins.accountguard.auth.application.exception.InvalidCredentialsException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidCurrentPasswordException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidRefreshTokenException;
import com.fabiomartins.accountguard.auth.application.exception.InvalidResetTokenException;
import com.fabiomartins.accountguard.auth.application.exception.UserNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({InvalidCredentialsException.class, InvalidRefreshTokenException.class})
    public ProblemDetail handleUnauthorized(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler({InvalidCurrentPasswordException.class, InvalidResetTokenException.class})
    public ProblemDetail handleBadAccountRequest(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleUserNotFound(UserNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
