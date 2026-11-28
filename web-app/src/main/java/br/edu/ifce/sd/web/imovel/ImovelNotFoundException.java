package br.edu.ifce.sd.web.imovel;

public class ImovelNotFoundException extends RuntimeException {

    public ImovelNotFoundException(String id) {
        super("Imóvel não encontrado: " + id);
    }
}
