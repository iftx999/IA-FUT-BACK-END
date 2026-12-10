package br.com.gestaofutebol.clube.dominio;

import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Time de futebol. Global (sem clube): serve tanto para clubes clientes quanto para adversários.
 * Nome único sem diferenciar acento nem maiúsculas. Não é editável pelos clubes, para um clube não
 * alterar o que os outros veem; correções entram por migração.
 */
public record Time(UUID id, String nome, String sigla) {

    public static final int TAMANHO_MAXIMO_NOME = 120;
    public static final int TAMANHO_MAXIMO_SIGLA = 10;

    public Time {
        Objects.requireNonNull(id, "id");
        nome = Textos.obrigatorio(nome, "nome", TAMANHO_MAXIMO_NOME);
        sigla = Textos.obrigatorio(sigla, "sigla", TAMANHO_MAXIMO_SIGLA).toUpperCase(Locale.ROOT);
    }

    public static Time novo(String nome, String sigla) {
        return new Time(UUID.randomUUID(), nome, sigla);
    }

    /** Nome normalizado: chave de busca e de unicidade ("São Paulo" = "sao paulo"). */
    public String nomeBusca() {
        return TextoDeBusca.normalizar(nome);
    }
}
