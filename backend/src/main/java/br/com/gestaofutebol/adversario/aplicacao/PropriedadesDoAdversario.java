package br.com.gestaofutebol.adversario.aplicacao;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuração do dossiê (T024), do relatório automático (T026) e da escalação provável (T029) do adversário.
 *
 * @param jogosNaForma quantos jogos formam a "forma recente". Padrão 5: decisão em aberto com a
 *     comissão técnica (docs/04-ia-adversario.md).
 * @param minimoDePenaltis a partir de quantas cobranças o dossiê mostra os batedores de pênalti (T027).
 *     Padrão 1 (toda cobrança registrada aparece, com a contagem): decisão em aberto com a comissão.
 */
@Validated
@ConfigurationProperties("gf.adversario")
public record PropriedadesDoAdversario(
        @Min(1) Integer jogosNaForma,
        @Min(1) Integer minimoDePenaltis,
        Automatico automatico,
        EscalacaoProvavel escalacaoProvavel,
        Cruzamento cruzamento) {

    public PropriedadesDoAdversario {
        if (jogosNaForma == null) {
            jogosNaForma = 5;
        }
        if (minimoDePenaltis == null) {
            minimoDePenaltis = 1;
        }
        if (automatico == null) {
            automatico = new Automatico(null, null, null, null, null, null, null);
        }
        if (escalacaoProvavel == null) {
            escalacaoProvavel = new EscalacaoProvavel(null);
        }
        if (cruzamento == null) {
            cruzamento = new Cruzamento(null, null);
        }
    }

    /**
     * Escalação provável do adversário (T029).
     *
     * @param jogosDeHistorico quantas escalações usadas, das mais recentes, contam para a formação mais usada
     *     e para o substituto de quem está fora. Padrão 5: decisão em aberto com a comissão técnica.
     */
    public record EscalacaoProvavel(@Min(1) Integer jogosDeHistorico) {

        public EscalacaoProvavel {
            jogosDeHistorico = jogosDeHistorico == null ? 5 : jogosDeHistorico;
        }
    }

    /**
     * Cruzamento com o seu elenco (T030). Os dois valores são decisões em aberto com a comissão técnica.
     *
     * @param minimoDeJogos menor amostra de jogos que entra numa comparação. Padrão 3
     * @param diferencaDeGols menor diferença entre médias de gols por jogo que vira risco ou vantagem. Padrão
     *     0,25
     */
    public record Cruzamento(
            @Min(1) Integer minimoDeJogos,
            @DecimalMin("0.01") BigDecimal diferencaDeGols) {

        public Cruzamento {
            minimoDeJogos = minimoDeJogos == null ? 3 : minimoDeJogos;
            diferencaDeGols = diferencaDeGols == null ? new BigDecimal("0.25") : diferencaDeGols;
        }
    }

    /**
     * Relatório automático depois de cada jogo (T026).
     *
     * @param revisoes antecedências das revisões antes do jogo. Padrão 48 h, 24 h e 2 h, da tarefa (os
     *     mesmos horários padrão de coleta das fontes)
     * @param esperaDaColeta quanto o relatório inicial espera as coletas que disparou antes de sair com o
     *     que tiver
     * @param esperaDaRevisao quanto depois do marco a revisão sai, para a coleta agendada da fonte naquele
     *     horário terminar e ser extraída
     * @param tentativas tentativas de cada execução antes de desistir (cada falha avisa o analista uma vez)
     * @param esperaEntreTentativas intervalo entre uma falha e a tentativa seguinte
     * @param lotesDeExtracao quantos lotes de textos pendentes extrair antes de gerar o relatório
     */
    public record Automatico(
            List<Duration> revisoes,
            Duration esperaDaColeta,
            Duration esperaDaRevisao,
            @Min(1) Integer tentativas,
            Duration esperaEntreTentativas,
            @Min(0) Integer lotesDeExtracao,
            @Min(1) Integer execucoesPorPassada) {

        public Automatico {
            revisoes = revisoes == null
                    ? List.of(Duration.ofHours(48), Duration.ofHours(24), Duration.ofHours(2))
                    : List.copyOf(revisoes);
            esperaDaColeta = esperaDaColeta == null ? Duration.ofMinutes(15) : esperaDaColeta;
            esperaDaRevisao = esperaDaRevisao == null ? Duration.ofMinutes(20) : esperaDaRevisao;
            tentativas = tentativas == null ? 3 : tentativas;
            esperaEntreTentativas = esperaEntreTentativas == null ? Duration.ofMinutes(10) : esperaEntreTentativas;
            lotesDeExtracao = lotesDeExtracao == null ? 5 : lotesDeExtracao;
            execucoesPorPassada = execucoesPorPassada == null ? 20 : execucoesPorPassada;
        }
    }
}
