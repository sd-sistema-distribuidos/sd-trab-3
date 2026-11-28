package br.edu.ifce.sd.web.imovel;

import static br.edu.ifce.sd.web.imovel.Chains.GENESIS;
import static br.edu.ifce.sd.web.imovel.Chains.cadastro;
import static br.edu.ifce.sd.web.imovel.Chains.transferencia;
import static org.assertj.core.api.Assertions.assertThat;

import br.edu.ifce.sd.web.blockchain.Block;
import br.edu.ifce.sd.web.blockchain.Operacao;
import java.util.List;
import org.junit.jupiter.api.Test;

class ImovelProjectionTest {

    private final List<Block> chain = List.of(
            GENESIS,
            cadastro(1, "IMV-1", "Rua A", "Maria"),
            cadastro(2, "IMV-2", "Rua B", "João"),
            transferencia(3, "IMV-1", "Rua A", "Pedro", "Maria"),
            transferencia(4, "IMV-1", "Rua A", "Ana", "Pedro"));

    @Test
    void estadoAtualEhOUltimoBlocoDeCadaImovel() {
        ImovelProjection p = ImovelProjection.of(chain);

        assertThat(p.imoveis()).extracting(Imovel::id, Imovel::proprietario, Imovel::ultimoBloco)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("IMV-1", "Ana", 4L),
                        org.assertj.core.groups.Tuple.tuple("IMV-2", "João", 2L));
        Imovel imv1 = p.find("IMV-1").orElseThrow();
        assertThat(imv1.cadastradoEm()).isEqualTo(chain.get(1).timestamp());
        assertThat(imv1.atualizadoEm()).isEqualTo(chain.get(4).timestamp());
        assertThat(imv1.endereco()).isEqualTo("Rua A");
    }

    @Test
    void historicoEmOrdemCronologica() {
        List<HistoricoItem> h = ImovelProjection.of(chain).historico("IMV-1");

        assertThat(h).extracting(HistoricoItem::bloco).containsExactly(1L, 3L, 4L);
        assertThat(h).extracting(HistoricoItem::operacao)
                .containsExactly(Operacao.CADASTRO, Operacao.TRANSFERENCIA, Operacao.TRANSFERENCIA);
        assertThat(h).extracting(HistoricoItem::proprietario).containsExactly("Maria", "Pedro", "Ana");
        assertThat(h.get(2).proprietarioAnterior()).isEqualTo("Pedro");
        assertThat(h.get(0).timestamp()).isBefore(h.get(1).timestamp());
    }

    @Test
    void ordenaPorIndiceMesmoSeACadeiaVierForaDeOrdem() {
        ImovelProjection p = ImovelProjection.of(List.of(chain.get(3), chain.get(1), GENESIS));

        assertThat(p.find("IMV-1").orElseThrow().proprietario()).isEqualTo("Pedro");
    }

    @Test
    void ignoraGeneseETransferenciaSemCadastro() {
        ImovelProjection p = ImovelProjection.of(List.of(GENESIS, transferencia(1, "X", "Rua", "B", "A")));

        assertThat(p.imoveis()).isEmpty();
        assertThat(p.historico("X")).isEmpty();
    }

    @Test
    void cadeiaSoComGeneseNaoTemImoveis() {
        assertThat(ImovelProjection.of(List.of(GENESIS)).imoveis()).isEmpty();
    }
}
