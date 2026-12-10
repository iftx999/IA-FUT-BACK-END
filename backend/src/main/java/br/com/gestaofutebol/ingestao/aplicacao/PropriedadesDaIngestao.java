package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.ingestao.dominio.LimiteDeRequisicoes;
import br.com.gestaofutebol.ingestao.dominio.PoliticaDeNovaTentativa;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração da ingestão ({@code gf.ingestao.*} no application.yml). Os horários de coleta de cada
 * fonte não estão aqui: são dado da fonte ({@code fonte_dados.antecedencias_min}).
 *
 * @param intervalo de quanto em quanto tempo o agendador procura coletas devidas
 * @param timeout tempo máximo de uma chamada ao conector
 * @param coletasSimultaneas quantas coletas rodam ao mesmo tempo em um ciclo
 * @param republicarApos idade mínima de um evento não confirmado para o agendador publicar de novo
 * @param limitePadrao limite de requisições de um conector sem limite próprio
 * @param limites limite próprio por código de conector
 * @param painel parâmetros do painel de saúde das fontes (T019)
 */
@ConfigurationProperties("gf.ingestao")
public record PropriedadesDaIngestao(
        Duration intervalo,
        Duration timeout,
        int coletasSimultaneas,
        Duration republicarApos,
        NovaTentativa novaTentativa,
        Limite limitePadrao,
        Map<String, Limite> limites,
        Painel painel) {

    public PropriedadesDaIngestao {
        limites = limites == null ? Map.of() : Map.copyOf(limites);
        painel = painel == null ? new Painel(Duration.ofDays(7)) : painel;
        if (coletasSimultaneas < 1) {
            throw new IllegalArgumentException("gf.ingestao.coletas-simultaneas é no mínimo 1");
        }
    }

    public record NovaTentativa(int tentativas, Duration esperaInicial, double multiplicador, Duration esperaMaxima) {

        public PoliticaDeNovaTentativa politica() {
            return new PoliticaDeNovaTentativa(tentativas, esperaInicial, multiplicador, esperaMaxima);
        }
    }

    /** @param janelaRecente quanto tempo para trás conta na taxa de falha, no tempo e no volume */
    public record Painel(Duration janelaRecente) {

        public Painel {
            if (janelaRecente == null || janelaRecente.isNegative() || janelaRecente.isZero()) {
                throw new IllegalArgumentException("gf.ingestao.painel.janela-recente precisa ser positiva");
            }
        }
    }

    public record Limite(int requisicoes, Duration periodo) {

        public LimiteDeRequisicoes criar() {
            return new LimiteDeRequisicoes(requisicoes, periodo);
        }
    }

    public Limite limiteDo(String conector) {
        return limites.getOrDefault(conector, limitePadrao);
    }
}
