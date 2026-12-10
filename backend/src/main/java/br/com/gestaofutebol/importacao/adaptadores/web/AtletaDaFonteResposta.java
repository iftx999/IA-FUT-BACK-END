package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.importacao.dominio.SugestaoDeElenco.Linha;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;

/** Uma linha do elenco da fonte (T036), com o que o clube já tem. */
public record AtletaDaFonteResposta(
        @Schema(description = "Id do atleta na fonte") String id,
        String nome,
        @Schema(types = {"integer", "null"}) Integer numero,

        @Schema(
                types = {"string", "null"},
                allowableValues = {"GOLEIRO", "DEFENSOR", "MEIO_CAMPISTA", "ATACANTE"},
                description = "Setor como a fonte informa; nulo se ela não informa")
        String posicaoGeral,

        @Schema(
                types = {"string", "null"},
                allowableValues = {"GOLEIRO"},
                description = "Só goleiro é sugerido: as demais posições o gestor escolhe")
        String posicaoSugerida,

        @Schema(
                types = {"string", "null"},
                format = "date",
                description = "Nula quando a fonte não tem na temporada: o gestor informa")
        LocalDate dataNascimento,

        @Schema(
                types = {"object", "null"},
                implementation = AtletaDoClubeResposta.class,
                description = "Atleta do elenco ligado a este da fonte; nulo se ainda não foi adicionado")
        AtletaDoClubeResposta noElenco,

        @Schema(
                types = {"object", "null"},
                implementation = AtletaDoClubeResposta.class,
                description = "Atleta do elenco, sem ligação, com o mesmo nome: dá para ligar em vez de duplicar")
        AtletaDoClubeResposta homonimo) {

    public record AtletaDoClubeResposta(UUID id, String nome, Posicao posicao, boolean ativo) {

        static AtletaDoClubeResposta de(Atleta a) {
            return new AtletaDoClubeResposta(a.id(), a.nome(), a.posicao(), a.ativo());
        }
    }

    static AtletaDaFonteResposta de(Linha l) {
        var a = l.naFonte();
        return new AtletaDaFonteResposta(
                a.id(),
                a.nome(),
                a.numero(),
                a.posicao() == null ? null : a.posicao().name(),
                l.posicaoSugerida().map(Posicao::name).orElse(null),
                l.dataNascimento(),
                l.noElenco().map(AtletaDoClubeResposta::de).orElse(null),
                l.homonimo().map(AtletaDoClubeResposta::de).orElse(null));
    }
}
