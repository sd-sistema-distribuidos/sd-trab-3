package br.edu.ifce.sd.blockchain.web;

import br.edu.ifce.sd.blockchain.model.Block;
import br.edu.ifce.sd.blockchain.service.ChainService;
import br.edu.ifce.sd.blockchain.service.NodeStatus;
import br.edu.ifce.sd.blockchain.service.ValidationResult;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API REST de leitura do nó (RD03). */
@RestController
@RequestMapping("/api")
public class ChainController {

    private final ChainService chainService;

    public ChainController(ChainService chainService) {
        this.chainService = chainService;
    }

    @GetMapping("/chain")
    public List<Block> chain() {
        return chainService.getChain();
    }

    @GetMapping("/chain/validate")
    public ValidationResult validate() {
        return chainService.validate();
    }

    @GetMapping("/status")
    public NodeStatus status() {
        return chainService.getStatus();
    }
}
