package br.edu.ifce.sd.web.api;

import br.edu.ifce.sd.web.blockchain.BlockchainRequestException;
import br.edu.ifce.sd.web.blockchain.BlockchainUnavailableException;
import br.edu.ifce.sd.web.blockchain.WriteBlockedException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
