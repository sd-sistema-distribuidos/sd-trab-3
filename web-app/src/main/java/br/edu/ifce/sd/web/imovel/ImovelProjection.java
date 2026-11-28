package br.edu.ifce.sd.web.imovel;

import br.edu.ifce.sd.web.blockchain.Block;
import br.edu.ifce.sd.web.blockchain.BlockData;
import br.edu.ifce.sd.web.blockchain.Operacao;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Projeção dos imóveis a partir da cadeia: o estado atual de cada {@code imovelId}
 * é dado pelo último bloco que o referencia. Nada é guardado (RD08): a projeção é
 * recalculada a cada leitura.
 */
public final class ImovelProjection {

    private final Map<String, Imovel> imoveis;
    private final Map<String, List<HistoricoItem>> historicos;

    private ImovelProjection(Map<String, Imovel> imoveis, Map<String, List<HistoricoItem>> historicos) {
        this.imoveis = imoveis;
        this.historicos = historicos;
    }

    public static ImovelProjection of(List<Block> chain) {
        Map<String, Imovel> imoveis = new LinkedHashMap<>();
        Map<String, List<HistoricoItem>> historicos = new LinkedHashMap<>();
        chain.stream()
                .filter(b -> b.data() != null && b.data().imovelId() != null)
                .sorted(Comparator.comparingLong(Block::index))
                .forEach(b -> apply(b, imoveis, historicos));
        return new ImovelProjection(imoveis, historicos);
    }

    private static void apply(Block b, Map<String, Imovel> imoveis, Map<String, List<HistoricoItem>> historicos) {
        BlockData d = b.data();
        Imovel atual = imoveis.get(d.imovelId());
        if (atual == null && d.operacao() != Operacao.CADASTRO) {
            return; // transferência de imóvel nunca cadastrado: ignorada
        }
        String endereco = d.endereco() != null ? d.endereco() : atual.endereco();
        imoveis.put(d.imovelId(), new Imovel(
                d.imovelId(),
                endereco,
                d.proprietario(),
                atual == null ? b.timestamp() : atual.cadastradoEm(),
                b.timestamp(),
                b.index()));
        historicos.computeIfAbsent(d.imovelId(), k -> new ArrayList<>()).add(new HistoricoItem(
                b.index(), b.timestamp(), d.operacao(), d.proprietario(), d.proprietarioAnterior(),
                endereco, b.hash()));
    }

    /** Imóveis na ordem de cadastro. */
    public List<Imovel> imoveis() {
        return List.copyOf(imoveis.values());
    }

    public Optional<Imovel> find(String id) {
        return Optional.ofNullable(imoveis.get(id));
    }

    /** Blocos do imóvel em ordem cronológica (ordem da cadeia). */
    public List<HistoricoItem> historico(String id) {
        return List.copyOf(historicos.getOrDefault(id, List.of()));
    }
}
