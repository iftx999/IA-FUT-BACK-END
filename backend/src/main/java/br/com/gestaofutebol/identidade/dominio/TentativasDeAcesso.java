package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.List;

/** Porta do registro de tentativas, usado pelos limites. */
public interface TentativasDeAcesso {

    enum Tipo {
        /** Senha errada, no login ou na troca da própria senha. */
        SENHA,
        RECUPERACAO,
        CONVITE,
        /** Código errado na verificação em duas etapas. */
        CODIGO
    }

    void registrar(Tipo tipo, String chave, Instant quando);

    /** As mais recentes desde o instante, da mais nova para a mais antiga. */
    List<Instant> recentes(Tipo tipo, String chave, Instant desde, int maximo);

    void esquecer(Tipo tipo, String chave);

    int apagarAntigas(Instant antesDe);
}
