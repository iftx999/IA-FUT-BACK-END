package br.com.gestaofutebol.clube.dominio;

import java.util.Objects;
import java.util.UUID;

/**
 * Clube cliente (tenant). Referencia um {@link Time} global. Seu id é a chave de isolamento. As cores
 * são opcionais: sem elas o app usa a identidade padrão.
 */
public record Clube(UUID id, UUID timeId, String nome, Serie serie, CorHex corPrimaria, CorHex corSecundaria) {

    public static final int TAMANHO_MAXIMO_NOME = 120;

    public Clube {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(timeId, "timeId");
        Objects.requireNonNull(serie, "serie");
        nome = Textos.obrigatorio(nome, "nome", TAMANHO_MAXIMO_NOME);
    }

    public Clube(UUID id, UUID timeId, String nome, Serie serie) {
        this(id, timeId, nome, serie, null, null);
    }

    public Clube comDadosBasicos(String novoNome, Serie novaSerie) {
        return new Clube(id, timeId, novoNome, novaSerie, corPrimaria, corSecundaria);
    }

    /** Secundária sem primária não faz sentido: o tema parte da primária. */
    public Clube comCores(CorHex primaria, CorHex secundaria) {
        if (primaria == null && secundaria != null) {
            throw new IllegalArgumentException("escolha a cor primária antes da secundária");
        }
        return new Clube(id, timeId, nome, serie, primaria, secundaria);
    }
}
