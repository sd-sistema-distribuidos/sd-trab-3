package br.edu.ifce.sd.web.imovel;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/imoveis")
public class ImovelController {

    private final ImovelService service;

    public ImovelController(ImovelService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OperacaoResult cadastrar(@Valid @RequestBody CadastroRequest req) {
        return service.cadastrar(req);
    }

    @GetMapping
    public List<Imovel> listar() {
        return service.listar();
    }

    @PostMapping("/{id}/transferencias")
    @ResponseStatus(HttpStatus.CREATED)
    public OperacaoResult transferir(@PathVariable String id, @Valid @RequestBody TransferenciaRequest req) {
        return service.transferir(id, req);
    }

    @GetMapping("/{id}/historico")
    public Historico historico(@PathVariable String id) {
        return service.historico(id);
    }
}
