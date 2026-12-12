package com.systemDesign.exception;

import org.slf4j.*;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import io.github.resilience4j.bulkhead.BulkheadFullException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({
            TransientDataAccessException.class,
            DataAccessResourceFailureException.class,
            CannotCreateTransactionException.class
    })
    public ProblemDetail handleDatabaseUnavailable(Exception ex) {

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Service temporarily unavailable. Please try again later.");

        problemDetail.setTitle("Service Unavailable");
        problemDetail.setProperty("errorCode", "DATABASE_UNAVAILABLE");

        return problemDetail;

    }

    @ExceptionHandler(BulkheadFullException.class)
    public ProblemDetail handleBulkheadFull(
            BulkheadFullException ex) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Server is busy. Please try again shortly.");

        problem.setTitle("Service Temporarily Busy");
        problem.setProperty("errorCode", "CAPACITY_EXCEEDED");

        return problem;
    }
}
