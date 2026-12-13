package com.example.repair_desk.web;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.example.repair_desk.application.InvalidRequestException;
import com.example.repair_desk.application.TechnicianNotFoundException;
import com.example.repair_desk.application.TicketNotFoundException;
import com.example.repair_desk.domain.InvalidTransitionException;
import com.example.repair_desk.infrastructure.report.ReportExportException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({InvalidRequestException.class, IllegalArgumentException.class})
    public ResponseEntity<ProblemDetail> handleInvalidRequest(RuntimeException exception) {
        return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException exception) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(GlobalExceptionHandler::fieldErrorMessage)
                .orElse("Request validation failed");
        return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", detail);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            ConstraintViolationException.class,
            HandlerMethodValidationException.class
    })
    public ResponseEntity<ProblemDetail> handleMalformedRequest(Exception exception) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "INVALID_REQUEST",
                "Malformed JSON, missing parameter or invalid enum value");
    }

    @ExceptionHandler(TicketNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleTicketNotFound(TicketNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "TICKET_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(TechnicianNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleTechnicianNotFound(TechnicianNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "TECHNICIAN_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(InvalidTransitionException.class)
    public ResponseEntity<ProblemDetail> handleInvalidTransition(InvalidTransitionException exception) {
        return problem(HttpStatus.CONFLICT, "INVALID_TRANSITION", exception.getMessage());
    }

    @ExceptionHandler(ReportExportException.class)
    public ResponseEntity<ProblemDetail> handleReportExport(ReportExportException exception) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "REPORT_EXPORT_FAILED", exception.getMessage());
    }

    private static String fieldErrorMessage(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }

    private static ResponseEntity<ProblemDetail> problem(
            HttpStatus status,
            String code,
            String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status,
                detail == null ? status.getReasonPhrase() : detail);
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("code", code);
        return ResponseEntity.status(status).body(problem);
    }
}
