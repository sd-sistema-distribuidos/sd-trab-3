package br.edu.ifce.sd.blockchain.web;

import br.edu.ifce.sd.blockchain.repository.ChainStorageException;
import br.edu.ifce.sd.blockchain.service.RoleNotAllowedException;
import br.edu.ifce.sd.blockchain.service.WriteBlockedException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ChainStorageException.class)
    public ResponseEntity<Map<String, String>> handleStorage(ChainStorageException e) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, e);
    }

    @ExceptionHandler(RoleNotAllowedException.class)
    public ResponseEntity<Map<String, String>> handleRole(RoleNotAllowedException e) {
        return error(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(WriteBlockedException.class)
    public ResponseEntity<Map<String, String>> handleBlocked(WriteBlockedException e) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, e);
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, RuntimeException e) {
        return ResponseEntity.status(status).body(Map.of("error", e.getMessage()));
    }
}
