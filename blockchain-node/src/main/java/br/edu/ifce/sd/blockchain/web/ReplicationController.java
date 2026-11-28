package br.edu.ifce.sd.blockchain.web;

import br.edu.ifce.sd.blockchain.client.ReplicationAck;
import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.service.InvalidBlockException;
import br.edu.ifce.sd.blockchain.service.ReplicaService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Recebimento de blocos replicados pelo coordenador (somente em réplica). */
@RestController
@RequestMapping("/api")
public class ReplicationController {

    private final ReplicaService replicaService;

    public ReplicationController(ReplicaService replicaService) {
        this.replicaService = replicaService;
    }

    /** 200 com a confirmação; 422 se o bloco for inválido; 409 se chamado no coordenador. */
    @PostMapping("/replicate")
    public ReplicationAck replicate(@RequestBody Block block) {
        return replicaService.receive(block);
    }

    @ExceptionHandler(InvalidBlockException.class)
    public ResponseEntity<Map<String, String>> handleInvalid(InvalidBlockException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("error", e.getMessage()));
    }
}
