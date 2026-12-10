package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Competição disputada pelo clube (ex.: Brasileirão Série A 2027). Pertence ao clube. */
public record Competicao(
        UUID id,
        UUID clubeId,
        String nome,
        Serie serie,
        int temporada,
        TipoCompeticao tipo,
        RegulamentoDisciplinar regulamento) {

    public static final int TAMANHO_MAXIMO_NOME = 120;
    public static final int TEMPORADA_MINIMA = 1900;
    public static final int TEMPORADA_MAXIMA = 2100;

    /** {@code serie} é opcional (nulo para competições sem série, como copas). */
    public Competicao {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(regulamento, "regulamento");
        nome = Objects.requireNonNullElse(nome, "").strip();
        if (nome.isEmpty() || nome.length() > TAMANHO_MAXIMO_NOME) {
            throw new IllegalArgumentException("nome da competição é obrigatório (até 120 caracteres)");
        }
        if (temporada < TEMPORADA_MINIMA || temporada > TEMPORADA_MAXIMA) {
            throw new IllegalArgumentException("temporada inválida");
        }
    }

    /** Competição nova com o regulamento disciplinar padrão. */
    public static Competicao nova(UUID clubeId, String nome, Serie serie, int temporada, TipoCompeticao tipo) {
        return nova(clubeId, nome, serie, temporada, tipo, RegulamentoDisciplinar.PADRAO);
    }

    public static Competicao nova(
            UUID clubeId,
            String nome,
            Serie serie,
            int temporada,
            TipoCompeticao tipo,
            RegulamentoDisciplinar regulamento) {
        return new Competicao(UUID.randomUUID(), clubeId, nome, serie, temporada, tipo, regulamento);
    }

    public Competicao comDados(
            String novoNome,
            Serie novaSerie,
            int novaTemporada,
            TipoCompeticao novoTipo,
            RegulamentoDisciplinar novoRegulamento) {
        return new Competicao(id, clubeId, novoNome, novaSerie, novaTemporada, novoTipo, novoRegulamento);
    }

    public Optional<Serie> serieOpcional() {
        return Optional.ofNullable(serie);
    }

    public String nomeBusca() {
        return TextoDeBusca.normalizar(nome);
    }
}
