package br.edu.ifce.sd.web.cluster;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ClusterController {

    private final ClusterService service;

    public ClusterController(ClusterService service) {
        this.service = service;
    }

    @GetMapping("/blockchain")
    public BlockchainView blockchain() {
        return service.blockchain();
    }

    @GetMapping("/blockchain/integridade")
    public IntegridadeView integridade() {
        return service.integridade();
    }

    @GetMapping("/nos")
    public NosView nos() {
        return service.nos();
    }
}
