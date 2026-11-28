package br.edu.ifce.sd.web.imovel;

import br.edu.ifce.sd.web.blockchain.Block;
import java.util.List;

/** Resposta de cadastro/transferência: estado resultante e bloco gerado. */
public record OperacaoResult(Imovel imovel, Block bloco, int confirmacoes, List<String> confirmadoPor) {
}
