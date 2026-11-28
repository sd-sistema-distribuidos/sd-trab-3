package br.edu.ifce.sd.blockchain.web;

import br.edu.ifce.sd.blockchain.model.BlockData;
import br.edu.ifce.sd.blockchain.service.BlockWriteService;
import br.edu.ifce.sd.blockchain.service.WriteResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Escrita de blocos (somente no coordenador). */
@RestController
@RequestMapping("/api")
public class BlockController {

    private final BlockWriteService writeService;

    public BlockController(BlockWriteService writeService) {
        this.writeService = writeService;
    }

    /** 201 se confirmado por maioria; 503 se nenhuma réplica confirmou; 409 se chamado numa réplica. */
    @PostMapping("/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    public WriteResult create(@Valid @RequestBody BlockData data) {
        return writeService.write(data);
    }
}
