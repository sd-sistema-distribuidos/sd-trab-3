package br.edu.ifce.sd.web.imovel;

import br.edu.ifce.sd.web.blockchain.BlockData;
import br.edu.ifce.sd.web.blockchain.BlockchainClient;
import br.edu.ifce.sd.web.blockchain.Operacao;
import br.edu.ifce.sd.web.blockchain.WriteResult;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Regras de negócio de imóveis (RF01–RF04). O estado é sempre lido da blockchain
 * e projetado em memória a cada chamada; a data/hora do registro é o timestamp do
 * bloco, definido pelo coordenador.
 */
@Service
public class ImovelService {

    private final BlockchainClient client;

    public ImovelService(BlockchainClient client) {
        this.client = client;
    }

    /** RF01. */
    public OperacaoResult cadastrar(CadastroRequest req) {
        String id = req.id().trim();
        if (projection().find(id).isPresent()) {
            throw new RegraNegocioException("Já existe imóvel cadastrado com o ID " + id);
        }
        BlockData data = new BlockData(Operacao.CADASTRO, id, req.endereco().trim(), req.proprietario().trim(), null);
        return toResult(null, client.write(data));
    }

    /** RF02. */
    public List<Imovel> listar() {
        return projection().imoveis();
    }

    /** RF03. */
    public OperacaoResult transferir(String id, TransferenciaRequest req) {
        Imovel atual = projection().find(id).orElseThrow(() -> new ImovelNotFoundException(id));
        String novo = req.novoProprietario().trim();
        if (novo.equalsIgnoreCase(atual.proprietario().trim())) {
            throw new RegraNegocioException("O novo proprietário deve ser diferente do atual (" + atual.proprietario() + ")");
        }
        BlockData data = new BlockData(Operacao.TRANSFERENCIA, id, atual.endereco(), novo, atual.proprietario());
        return toResult(atual, client.write(data));
    }

    /** RF04. */
    public Historico historico(String id) {
        ImovelProjection p = projection();
        Imovel imovel = p.find(id).orElseThrow(() -> new ImovelNotFoundException(id));
        return new Historico(id, imovel.proprietario(), p.historico(id));
    }

    private ImovelProjection projection() {
        return ImovelProjection.of(client.getChain().blocks());
    }

    /** Estado resultante da escrita; {@code anterior} é nulo no cadastro. */
    private static OperacaoResult toResult(Imovel anterior, WriteResult w) {
        var b = w.block();
        var d = b.data();
        Imovel imovel = new Imovel(d.imovelId(), d.endereco(), d.proprietario(),
                anterior == null ? b.timestamp() : anterior.cadastradoEm(), b.timestamp(), b.index());
        return new OperacaoResult(imovel, b, w.confirmations(), w.confirmedBy());
    }
}
