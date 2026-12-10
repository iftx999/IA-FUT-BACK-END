package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.ingestao.adaptadores.apifootball.ServidorDaApiFootball;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base dos testes de integração que falam com a API-Football: o contexto aponta para o servidor local
 * com as respostas reais gravadas ({@link ServidorDaApiFootball}), sem cache no catálogo. Todas as
 * subclasses compartilham o mesmo contexto. Nunca chama a API real.
 */
public abstract class ComApiFootballLocal {

    protected static final ServidorDaApiFootball API = ServidorDaApiFootball.compartilhado();

    @DynamicPropertySource
    static void apontarParaOServidorLocal(DynamicPropertyRegistry registro) {
        registro.add("gf.conectores.api-football.url-base", API::url);
        registro.add("gf.conectores.api-football.chave", () -> ServidorDaApiFootball.CHAVE);
        registro.add("gf.conectores.api-football.cache-do-catalogo", () -> "PT0S");
        registro.add("gf.ingestao.limites.api-football.requisicoes", () -> "100000");
    }
}
