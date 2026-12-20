package com.fabiomartins.accountguard.bff.api;

import com.fabiomartins.accountguard.bff.application.InvalidVerificationCodeException;
import com.fabiomartins.accountguard.bff.application.LoginRejectedException;
import com.fabiomartins.accountguard.bff.infrastructure.client.DownstreamException;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionAuthenticator;
import com.fabiomartins.accountguard.bff.infrastructure.session.SessionExpiredException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private final SessionAuthenticator sessionAuthenticator;

    public ApiExceptionHandler(SessionAuthenticator sessionAuthenticator) {
        this.sessionAuthenticator = sessionAuthenticator;
    }

    /** Passes the service's answer through unchanged (status, problem details, Retry-After). */
    @ExceptionHandler(DownstreamException.class)
    public ResponseEntity<byte[]> handleDownstream(DownstreamException ex) {
        return ResponseEntity.status(ex.getStatus())
                .headers(ex.getHeaders())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ex.getBody());
    }

    @ExceptionHandler(LoginRejectedException.class)
    public ProblemDetail handleLoginRejected(LoginRejectedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(InvalidVerificationCodeException.class)
    public ProblemDetail handleInvalidCode(InvalidVerificationCodeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(SessionExpiredException.class)
    public ProblemDetail handleSessionExpired(SessionExpiredException ex, HttpServletRequest request) {
        sessionAuthenticator.signOut(request);
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }
}
