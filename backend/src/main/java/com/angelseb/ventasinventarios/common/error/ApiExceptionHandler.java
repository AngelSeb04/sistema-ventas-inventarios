package com.angelseb.ventasinventarios.common.error;

import org.postgresql.util.PSQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.sql.SQLException;
import java.util.LinkedHashMap;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException exception) {
        return ResponseEntity.status(exception.status()).body(exception.error());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> handleIntegrityViolation(DataIntegrityViolationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof PSQLException violation && "23505".equals(violation.getSQLState())
                    && violation.getServerErrorMessage() != null && violation.getServerErrorMessage().getConstraint() != null) {
                switch (violation.getServerErrorMessage().getConstraint()) {
                    case "ux_categories_name_lower":
                        return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(new ApiError("CATEGORY_NAME_TAKEN", "El nombre de categoría ya está en uso."));
                    case "uq_products_sku":
                        return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(new ApiError("SKU_TAKEN", "El SKU ya está en uso."));
                    default:
                        break;
                }
            }
        }
        return handleUnexpected();
    }

    @ExceptionHandler({PessimisticLockingFailureException.class, QueryTimeoutException.class})
    ResponseEntity<ApiError> handleLockFailure() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiError("RESOURCE_BUSY", "El recurso está ocupado. Vuelve a intentar la operación."));
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ApiError> handleDataAccessFailure(DataAccessException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql
                    && ("55P03".equals(sql.getSQLState()) || "40P01".equals(sql.getSQLState()))) {
                return handleLockFailure();
            }
        }
        return handleUnexpected();
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var errors = new LinkedHashMap<String, String>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return ResponseEntity.status(status).headers(headers)
                .body(new ApiError("INVALID_REQUEST", "Revisa los campos de la solicitud.", errors));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var error = status.is5xxServerError()
                ? new ApiError("INTERNAL_ERROR", "No se pudo completar la operación.")
                : new ApiError("INVALID_REQUEST", "La solicitud no es válida para esta ruta.");
        return super.handleExceptionInternal(exception, error, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected() {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("INTERNAL_ERROR", "No se pudo completar la operación."));
    }
}
