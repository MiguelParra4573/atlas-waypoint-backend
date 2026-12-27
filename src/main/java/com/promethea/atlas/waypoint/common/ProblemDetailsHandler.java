package com.promethea.atlas.waypoint.common;

import com.promethea.atlas.waypoint.common.ratelimit.RateLimitedException;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.result.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestControllerAdvice
public class ProblemDetailsHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailsHandler.class);

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleNotFound(NotFoundException excepcion, ServerWebExchange exchange) {
        registrar(exchange, excepcion);
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, excepcion.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException excepcion, ServerWebExchange exchange) {
        registrar(exchange, excepcion);
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, excepcion.getMessage());
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail handleBusinessRule(
            BusinessRuleException excepcion, ServerWebExchange exchange) {
        registrar(exchange, excepcion);
        ProblemDetail problemDetail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.UNPROCESSABLE_CONTENT, excepcion.getMessage());
        excepcion.campo().ifPresent(campo -> problemDetail.setProperty("field", campo));
        return problemDetail;
    }

    @ExceptionHandler(ValidacionMultipleException.class)
    public ProblemDetail handleValidacionMultiple(ValidacionMultipleException excepcion) {
        ProblemDetail problemDetail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.UNPROCESSABLE_CONTENT, excepcion.getMessage());
        problemDetail.setProperty("errors", excepcion.errores());
        return problemDetail;
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ProblemDetail handleUnauthorized(
            UnauthorizedException excepcion, ServerWebExchange exchange) {
        registrar(exchange, excepcion);
        ProblemDetail problemDetail =
                ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, excepcion.getMessage());
        excepcion.codigo().ifPresent(codigo -> problemDetail.setProperty("code", codigo));
        return problemDetail;
    }

    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ProblemDetail handleServicioNoDisponible(
            ServicioNoDisponibleException excepcion, ServerWebExchange exchange) {
        registrar(exchange, excepcion);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, excepcion.getMessage());
    }

    @ExceptionHandler(RateLimitedException.class)
    public ResponseEntity<ProblemDetail> handleRateLimited(RateLimitedException excepcion) {
        ProblemDetail problemDetail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.TOO_MANY_REQUESTS, excepcion.getMessage());
        problemDetail.setProperty("code", "RATE_LIMITED");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(
                        HttpHeaders.RETRY_AFTER,
                        String.valueOf(excepcion.reintentarEn().toSeconds()))
                .body(problemDetail);
    }

    /**
     * Cualquier otro fallo: mensaje sereno para la persona y el detalle completo en el log. Lo que
     * ya trae su propio código HTTP y lo de seguridad siguen su camino.
     */
    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<ProblemDetail>> handleInesperado(
            Exception excepcion, ServerWebExchange exchange) {
        if (excepcion instanceof ErrorResponse
                || excepcion instanceof AccessDeniedException
                || excepcion instanceof AuthenticationException
                || AnnotatedElementUtils.hasAnnotation(
                        excepcion.getClass(), ResponseStatus.class)) {
            return Mono.error(excepcion);
        }
        LOG.error(
                "[{}] Error no controlado en {} {}",
                exchange.getRequest().getId(),
                exchange.getRequest().getMethod(),
                exchange.getRequest().getPath().value(),
                excepcion);
        return Mono.just(
                ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(
                                ProblemDetail.forStatusAndDetail(
                                        HttpStatus.INTERNAL_SERVER_ERROR,
                                        mensajeDe(HttpStatus.INTERNAL_SERVER_ERROR))));
    }

    /** El dato técnico que ya no va en el mensaje queda aquí, junto a la ruta. */
    private static void registrar(ServerWebExchange exchange, ErrorDeNegocio excepcion) {
        LOG.info(
                "[{}] {} {}: {} (referencia: {})",
                exchange.getRequest().getId(),
                exchange.getRequest().getMethod(),
                exchange.getRequest().getPath().value(),
                excepcion.getClass().getSimpleName(),
                excepcion.referencia());
    }

    /**
     * Los errores que arma Spring traen textos en inglés y con nombres internos. Se reemplazan
     * aquí; solo el {@link ResponseStatusException} que lanza el propio código conserva el suyo.
     */
    @Override
    protected Mono<ResponseEntity<Object>> handleExceptionInternal(
            Exception ex,
            @Nullable Object body,
            @Nullable HttpHeaders headers,
            HttpStatusCode status,
            ServerWebExchange exchange) {
        Object cuerpo = body;
        boolean deSpring =
                !(ex instanceof WebExchangeBindException)
                        && ex.getClass() != ResponseStatusException.class;
        if (deSpring) {
            if (cuerpo == null && ex instanceof ErrorResponse respuesta) {
                cuerpo = respuesta.getBody();
            }
            if (cuerpo instanceof ProblemDetail problema) {
                LOG.info(
                        "[{}] {} {}: {} ({})",
                        exchange.getRequest().getId(),
                        exchange.getRequest().getMethod(),
                        exchange.getRequest().getPath().value(),
                        status,
                        ex.getMessage());
                problema.setDetail(mensajeDe(status));
            }
        }
        return super.handleExceptionInternal(ex, cuerpo, headers, status, exchange);
    }

    private static String mensajeDe(HttpStatusCode estado) {
        return switch (estado.value()) {
            case 404 -> "No encontramos lo que buscas.";
            case 405 -> "Esta acción no está disponible.";
            case 406, 415 -> "No pudimos leer ese formato. Revisa el archivo o los datos enviados.";
            case 413 -> "Los datos enviados son demasiado grandes.";
            default ->
                    estado.is5xxServerError()
                            ? "Algo falló de nuestro lado. Inténtalo de nuevo en unos minutos."
                            : "No pudimos procesar la solicitud. Revisa los datos e inténtalo de"
                                    + " nuevo.";
        };
    }

    private static Map<String, String> aError(FieldError error) {
        String mensaje =
                error.isBindingFailure()
                        ? "El formato no es válido"
                        : Objects.requireNonNullElse(
                                error.getDefaultMessage(), "Revisa este valor");
        return Map.of("field", error.getField(), "message", mensaje);
    }

    @Override
    protected Mono<ResponseEntity<Object>> handleWebExchangeBindException(
            WebExchangeBindException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            ServerWebExchange exchange) {
        ProblemDetail problemDetail =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.UNPROCESSABLE_CONTENT, "Revisa los datos ingresados.");
        problemDetail.setProperty(
                "errors", ex.getFieldErrors().stream().map(ProblemDetailsHandler::aError).toList());

        return handleExceptionInternal(
                ex, problemDetail, headers, HttpStatus.UNPROCESSABLE_CONTENT, exchange);
    }
}
