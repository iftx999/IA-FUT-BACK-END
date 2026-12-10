package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.dominio.ItemDoRelatorio;
import br.com.gestaofutebol.adversario.dominio.Origem;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.Afirmacao;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.SecaoEscrita;
import br.com.gestaofutebol.adversario.dominio.RelatorioGerado;
import br.com.gestaofutebol.adversario.dominio.SecaoDoRelatorio;
import br.com.gestaofutebol.adversario.dominio.TipoDeItem;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Relatório do adversário. Cada afirmação traz o selo (o mais fraco entre os itens citados) e os ids dos
 * itens; cada item traz as origens (partidas, fatos e atletas do clube). O que falta vem em {@code semDado}.
 */
record RelatorioDoAdversarioResposta(
        UUID id,
        int versao,
        Instant geradoEm,

        @Schema(description = "Versão da estrutura do relatório")
        int formato,

        UUID partidaId,
        UUID dossieId,
        int dossieVersao,
        UUID adversarioId,
        String adversarioNome,
        List<SecaoDoRelatorioResposta> secoes,
        List<ItemDoRelatorioResposta> itens,

        @Schema(description = "Fatos verificados por trás das afirmações")
        List<UUID> fatosCitados,

        @Schema(
                types = {"string", "null"},
                description = "Modelo que redigiu; nulo quando nenhuma seção tinha dado")
        String modelo,

        @Schema(types = {"string", "null"}) String versaoPrompt,

        int tentativas,

        @Schema(description = "Parágrafos sem citação descartados na validação")
        int paragrafosRemovidos) {

    static RelatorioDoAdversarioResposta de(RelatorioGerado g) {
        var r = g.relatorio();
        return new RelatorioDoAdversarioResposta(
                g.id(),
                g.versao(),
                g.geradoEm(),
                r.formato(),
                r.partidaId(),
                r.dossieId(),
                r.dossieVersao(),
                r.adversarioId(),
                r.adversarioNome(),
                r.secoes().stream().map(SecaoDoRelatorioResposta::de).toList(),
                r.itens().stream().map(ItemDoRelatorioResposta::de).toList(),
                List.copyOf(r.fatosCitados()),
                r.modelo(),
                r.versaoPrompt(),
                r.tentativas(),
                r.paragrafosRemovidos());
    }

    record SecaoDoRelatorioResposta(
            SecaoDoRelatorio codigo,
            String titulo,
            List<AfirmacaoResposta> afirmacoes,

            @Schema(description = "O que falta, escrito pelo sistema (nunca pelo LLM)")
            List<String> semDado) {

        static SecaoDoRelatorioResposta de(SecaoEscrita s) {
            return new SecaoDoRelatorioResposta(
                    s.secao(),
                    s.titulo(),
                    s.afirmacoes().stream().map(AfirmacaoResposta::de).toList(),
                    s.semDado());
        }
    }

    record AfirmacaoResposta(String texto, SeloDoRelatorio selo, String rotuloDoSelo, List<String> itens) {

        static AfirmacaoResposta de(Afirmacao a) {
            return new AfirmacaoResposta(a.texto(), a.selo(), a.selo().rotulo(), a.itens());
        }
    }

    record ItemDoRelatorioResposta(
            String id,
            SecaoDoRelatorio secao,

            @Schema(
                    types = {"string", "null"},
                    allowableValues = {"RISCO", "ATENCAO", "VANTAGEM"},
                    description = "Só nos itens do cruzamento com o seu time")
            TipoDeItem tipo,

            String descricao,
            SeloDoRelatorio selo,
            String rotuloDoSelo,
            List<OrigemDoItemResposta> origens) {

        static ItemDoRelatorioResposta de(ItemDoRelatorio i) {
            return new ItemDoRelatorioResposta(
                    i.id(),
                    i.secao(),
                    i.tipo(),
                    i.descricao(),
                    i.selo(),
                    i.selo().rotulo(),
                    i.origens().stream()
                            .map(o -> new OrigemDoItemResposta(o.tipo(), o.id()))
                            .toList());
        }
    }

    record OrigemDoItemResposta(Origem.Tipo tipo, UUID id) {}
}
