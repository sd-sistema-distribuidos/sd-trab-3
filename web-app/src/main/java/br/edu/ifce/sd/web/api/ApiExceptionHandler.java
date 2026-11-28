package br.edu.ifce.sd.web.api;

import br.edu.ifce.sd.web.blockchain.BlockchainRequestException;
import br.edu.ifce.sd.web.blockchain.BlockchainUnavailableException;
import br.edu.ifce.sd.web.blockchain.WriteBlockedException;
import br.edu.ifce.sd.web.imovel.ImovelNotFoundException;
import br.edu.ifce.sd.web.imovel.RegraNegocioException;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Converte falhas da blockchain em respostas HTTP da aplicação web. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(WriteBlockedException.class)
    public ResponseEntity<Map<String, String>> handleWriteBlocked(WriteBlockedException e) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(BlockchainUnavailableException.class)
    public ResponseEntity<Map<String, String>> handleUnavailable(BlockchainUnavailableException e) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(BlockchainRequestException.class)
    public ResponseEntity<Map<String, String>> handleRequest(BlockchainRequestException e) {
        HttpStatus status = HttpStatus.resolve(e.getStatus());
        return error(status == null ? HttpStatus.BAD_REQUEST : status, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleInvalid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleUnreadable(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "Corpo da requisição ausente ou JSON inválido");
    }

    @ExceptionHandler(ImovelNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(ImovelNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<Map<String, String>> handleRegra(RegraNegocioException e) {
        return error(HttpStatus.CONFLICT, e.getMessage());
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
