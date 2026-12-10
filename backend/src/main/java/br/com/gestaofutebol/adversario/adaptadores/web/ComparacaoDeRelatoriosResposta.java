package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.aplicacao.RelatorioDoAdversarioServico.Comparacao;
import br.com.gestaofutebol.adversario.dominio.MudancasNoRelatorio;
import br.com.gestaofutebol.adversario.dominio.SecaoDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/**
 * O que mudou entre duas versões do relatório (T028). Compara os itens do dossiê e o "sem dado", nunca o
 * texto do LLM: a mesma informação com outra redação não é mudança.
 */
record ComparacaoDeRelatoriosResposta(
        UUID id,
        int versao,

        @Schema(
                types = {"string", "null"},
                format = "uuid",
                description = "Nulo na primeira versão")
        UUID anteriorId,

        @Schema(types = {"integer", "null"}) Integer anteriorVersao,
        List<MudancaResposta> mudancas) {

    record MudancaResposta(
            SecaoDoRelatorio secao,
            MudancasNoRelatorio.Tipo tipo,

            @Schema(description = "A linha como está agora (ou como era, se saiu)")
            String texto,

            @Schema(
                    types = {"string", "null"},
                    description = "O texto de antes, quando o assunto mudou")
            String anterior,

            @Schema(nullable = true) SeloDoRelatorio seloAntes,
            @Schema(nullable = true) SeloDoRelatorio seloAgora,

            @Schema(description = "Frase pronta, como no aviso")
            String frase) {}

    static ComparacaoDeRelatoriosResposta de(Comparacao c) {
        return new ComparacaoDeRelatoriosResposta(
                c.atual().id(),
                c.atual().versao(),
                c.anterior().map(a -> a.id()).orElse(null),
                c.anterior().map(a -> a.versao()).orElse(null),
                c.mudancas().stream()
                        .map(m -> new MudancaResposta(
                                m.secao(), m.tipo(), m.texto(), m.anterior(), m.seloAntes(), m.seloAgora(), m.frase()))
                        .toList());
    }
}
