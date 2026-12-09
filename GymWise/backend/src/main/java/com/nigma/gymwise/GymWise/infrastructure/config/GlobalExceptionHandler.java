package com.nigma.gymwise.GymWise.infrastructure.config;

import com.nigma.gymwise.GymWise.domain.model.payment.IllegalPaymentTransitionException;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentSecurityException;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentTransactionNotFoundException;
import com.nigma.gymwise.GymWise.domain.model.payment.UnsupportedPaymentGatewayException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationExceptions(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        ProblemDetail problem = buildProblem(HttpStatus.BAD_REQUEST, "Error de validación de campos",
                "Uno o más campos de la petición no son válidos.", request);
        problem.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolationException(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
        String detail = (msg.contains("foreign key") || msg.contains("llave foránea") || msg.contains("constraint"))
                ? "No se puede eliminar este registro porque tiene datos asociados (membresías, historial, dietas, etc.)."
                : "Error de integridad de datos. Es posible que el registro ya exista (ej. correo duplicado).";
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(buildProblem(HttpStatus.CONFLICT, "Conflicto de integridad de datos", detail, request));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgumentException(
            IllegalArgumentException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(buildProblem(HttpStatus.BAD_REQUEST, "Argumento inválido", ex.getMessage(), request));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ProblemDetail> handleIllegalStateException(
            IllegalStateException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(buildProblem(HttpStatus.CONFLICT, "Operación no permitida en el estado actual", ex.getMessage(), request));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ProblemDetail> handleNoSuchElementException(
            NoSuchElementException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(buildProblem(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage(), request));
    }

    @ExceptionHandler({AccessDeniedException.class, SecurityException.class})
    public ResponseEntity<ProblemDetail> handleAccessDeniedException(
            Exception ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(buildProblem(HttpStatus.FORBIDDEN, "Acceso denegado", ex.getMessage(), request));
    }

    @ExceptionHandler(PaymentTransactionNotFoundException.class)
    public ResponseEntity<ProblemDetail> handlePaymentNotFound(
            PaymentTransactionNotFoundException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(buildProblem(HttpStatus.NOT_FOUND, "Transacción de pago no encontrada", ex.getMessage(), request));
    }

    @ExceptionHandler(PaymentSecurityException.class)
    public ResponseEntity<ProblemDetail> handlePaymentSecurity(
            PaymentSecurityException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(buildProblem(HttpStatus.UNAUTHORIZED, "Error de seguridad o firma criptográfica inválida", ex.getMessage(), request));
    }

    @ExceptionHandler(IllegalPaymentTransitionException.class)
    public ResponseEntity<ProblemDetail> handleIllegalPaymentTransition(
            IllegalPaymentTransitionException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(buildProblem(HttpStatus.CONFLICT, "Transición de estado de pago no permitida", ex.getMessage(), request));
    }

    @ExceptionHandler(UnsupportedPaymentGatewayException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedGateway(
            UnsupportedPaymentGatewayException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(buildProblem(HttpStatus.BAD_REQUEST, "Pasarela de pago no soportada o no configurada", ex.getMessage(), request));
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthenticationException(
            org.springframework.security.core.AuthenticationException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(buildProblem(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas", "El correo o la contraseña ingresada son incorrectos.", request));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneralException(
            Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(buildProblem(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Error interno del servidor",
                        "Ha ocurrido un error inesperado al procesar la solicitud.", request));
    }

    private ProblemDetail buildProblem(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        // Propiedades de retrocompatibilidad para consumidores frontend existentes
        problem.setProperty("error", detail != null ? detail : title);
        problem.setProperty("message", detail != null ? detail : title);
        return problem;
    }
}
