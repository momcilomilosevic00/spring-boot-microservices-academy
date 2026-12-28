package com.academy.order.exception;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.Errors;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalRestExceptionHandler {
    @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
    public ProblemDetail optimisticConflict(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "Concurrent modification; reload and retry if appropriate");
    }

    @ExceptionHandler(org.springframework.dao.PessimisticLockingFailureException.class)
    public ProblemDetail lockConflict(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "Order is busy; reload and retry if appropriate");
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ProblemDetail integrityConflict(RuntimeException ex) {
        if (com.academy.order.idempotency.DatabaseErrors.unique(ex,
                "uq_items_order_product"))
            return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Product already exists in this order");
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
            "Database integrity operation failed");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badArgument(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            "Invalid request argument");
    }

    @ExceptionHandler(OrderItemNotFoundException.class)
    public ProblemDetail itemNotFound(OrderItemNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(OrderRuleException.class)
    public ProblemDetail orderRule(OrderRuleException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }


    @ExceptionHandler(OrderNotFoundException.class)
    public ProblemDetail orderNotFound(OrderNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ProblemDetail conflict(IdempotencyConflictException ex) {
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail invalidBody(MethodArgumentNotValidException ex) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        addBeanErrors(errors, ex.getBindingResult(), "request");
        return validationProblem(errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail invalidMethod(HandlerMethodValidationException ex) {
        if (ex.isForReturnValue()) {
            return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Response validation failed");
        }

        Map<String, List<String>> errors = new LinkedHashMap<>();
        for (var result : ex.getParameterValidationResults()) {
            var parameter = result.getMethodParameter();
            String name = parameter.getParameterName();
            if (name == null) {
                name = "parameter" + parameter.getParameterIndex();
            }
            var header = parameter.getParameterAnnotation(
                RequestHeader.class);
            if (header != null
                    && "Idempotency-Key".equalsIgnoreCase(header.value())) {
                name = "idempotencyKey";
            }
            if (result instanceof ParameterErrors beanErrors) {
                addBeanErrors(errors, beanErrors, name);
            } else {
                for (var error : result.getResolvableErrors()) {
                    addError(errors, name, error);
                }
            }
        }
        return validationProblem(errors);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail missingHeader(MissingRequestHeaderException ex) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        String name = "Idempotency-Key".equalsIgnoreCase(ex.getHeaderName())
            ? "idempotencyKey" : ex.getHeaderName();
        errors.put(name, List.of("Required header is missing"));
        return validationProblem(errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail unreadableBody(HttpMessageNotReadableException ex) {
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST,
            "Request body is missing or unreadable");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail invalidType(MethodArgumentTypeMismatchException ex) {
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST,
            "Invalid value for parameter " + ex.getName());
    }

    private ProblemDetail validationProblem(
            Map<String, List<String>> errors) {
        var problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setProperty("errors", errors);
        return problem;
    }

    private void addBeanErrors(Map<String, List<String>> errors,
            Errors beanErrors, String objectKey) {
        for (var error : beanErrors.getFieldErrors()) {
            addError(errors, error.getField(), error);
        }
        for (var error : beanErrors.getGlobalErrors()) {
            addError(errors, objectKey, error);
        }
    }

    private void addError(Map<String, List<String>> errors,
            String key, MessageSourceResolvable error) {
        String message = error.getDefaultMessage();
        errors.computeIfAbsent(key, ignored -> new ArrayList<>())
            .add(message != null ? message : "Validation failed");
    }
}
