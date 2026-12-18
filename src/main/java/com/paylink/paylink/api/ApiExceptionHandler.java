package com.paylink.paylink.api;

import com.paylink.paylink.account.DuplicateAccountException;
import com.paylink.paylink.account.PermissionDeniedException;
import com.paylink.paylink.payment.IdempotencyConflictException;
import com.paylink.paylink.payment.IdempotencyExpiredException;
import com.paylink.paylink.payment.InquiryNotPayableException;
import com.paylink.paylink.payment.PaymentNotRetryableException;
import com.paylink.paylink.payment.inquiry.NoOutstandingBillException;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import com.paylink.paylink.payment.port.InvalidBillerInputException;
import com.paylink.paylink.payment.port.UnknownBillerServiceException;
import com.paylink.paylink.reconciliation.SettlementCsvParser.SettlementFileParsingException;
import com.paylink.paylink.wallet.DuplicateHoldException;
import com.paylink.paylink.wallet.InsufficientFundsException;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.stream.Collectors;

/** Turns domain exceptions into one consistent JSON error. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOG =
            LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": "
                        + error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));

        return build(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingRequestHeaderException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ErrorResponse> handleUnreadable(
            Exception exception,
            HttpServletRequest request
    ) {
        String message = exception instanceof MissingRequestHeaderException
                ? exception.getMessage()
                : "Malformed request body or parameter";

        return build(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(PermissionDeniedException.class)
    public ResponseEntity<ErrorResponse> handlePermission(
            PermissionDeniedException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.FORBIDDEN,
                messageOf(exception, "Permission denied"),
                request
        );
    }

    @ExceptionHandler({
            DuplicateAccountException.class,
            DuplicateHoldException.class,
            IdempotencyConflictException.class,
            IdempotencyExpiredException.class,
            PaymentNotRetryableException.class,
            IllegalStateException.class
    })
    public ResponseEntity<ErrorResponse> handleConflict(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.CONFLICT,
                messageOf(exception, "Conflict"),
                request
        );
    }

    @ExceptionHandler(InvalidBillerInputException.class)
    public ResponseEntity<ErrorResponse> handleInvalidBillerInput(
            InvalidBillerInputException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.BAD_REQUEST,
                messageOf(exception, "Invalid biller input"),
                request
        );
    }

    @ExceptionHandler({
            InquiryNotPayableException.class,
            NoOutstandingBillException.class
    })
    public ResponseEntity<ErrorResponse> handleUnprocessable(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.UNPROCESSABLE_ENTITY,
                messageOf(exception, "Request cannot be processed"),
                request
        );
    }

    @ExceptionHandler(UnknownBillerServiceException.class)
    public ResponseEntity<ErrorResponse> handleUnknownService(
            UnknownBillerServiceException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.NOT_FOUND,
                messageOf(exception, "Biller service not found"),
                request
        );
    }

    @ExceptionHandler(BillerTimeoutException.class)
    public ResponseEntity<ErrorResponse> handleBillerTimeout(
            BillerTimeoutException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.GATEWAY_TIMEOUT,
                messageOf(exception, "Biller did not answer"),
                request
        );
    }

    @ExceptionHandler(BillerUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleBillerUnavailable(
            BillerUnavailableException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.SERVICE_UNAVAILABLE,
                messageOf(exception, "Biller is unavailable"),
                request
        );
    }

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientFunds(
            InsufficientFundsException exception,
            HttpServletRequest request
    ) {
        return build(
                HttpStatus.UNPROCESSABLE_ENTITY,
                messageOf(exception, "Insufficient funds"),
                request
        );
    }

    /**
     * The services report both bad input and missing rows with
     * IllegalArgumentException, so "... not found ..." becomes 404.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleBadArgument(
            IllegalArgumentException exception,
            HttpServletRequest request
    ) {
        String message = messageOf(exception, "Invalid request");

        HttpStatus status = message.toLowerCase().contains("not found")
                ? HttpStatus.NOT_FOUND
                : HttpStatus.BAD_REQUEST;

        return build(status, message, request);
    }

    @ExceptionHandler(SettlementFileParsingException.class)
    public ResponseEntity<ErrorResponse> handleSettlementFileParsing(
            SettlementFileParsingException exception,
            HttpServletRequest request
    ) {
        String message = messageOf(exception, "Invalid settlement file");

        LOG.warn(
                "Settlement file parsing failed on {}: {}",
                request.getRequestURI(),
                message
        );

        return build(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(
            Exception exception,
            HttpServletRequest request
    ) {
        LOG.error("Unexpected error on {}", request.getRequestURI(),
                exception);

        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unexpected server error",
                request
        );
    }

    private String messageOf(Exception exception, String fallback) {
        return exception.getMessage() == null
                ? fallback
                : exception.getMessage();
    }

    private ResponseEntity<ErrorResponse> build(
            HttpStatus status,
            String message,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(status).body(new ErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI()
        ));
    }
}