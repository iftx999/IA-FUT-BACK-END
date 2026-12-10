package br.com.gestaofutebol.ingestao.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.ingestao.dominio.ColetaRecusadaException;
import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.LimiteDeRequisicoes;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.PartidaParaColeta;
import br.com.gestaofutebol.ingestao.dominio.PoliticaDeNovaTentativa;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ExecutorDeConectorTest {

    private static final DadoBruto DADO = new DadoBruto("{}".getBytes(), "application/json", "https://x");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC);

    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final List<Duration> esperas = new ArrayList<>();
    private LimiteDeRequisicoes limite = new LimiteDeRequisicoes(100, Duration.ofMinutes(1));

    @AfterEach
    void fechar() {
        threads.shutdownNow();
    }

    private ExecutorDeConector executor(Duration timeout) {
        return new ExecutorDeConector(
                new PoliticaDeNovaTentativa(3, Duration.ofSeconds(1), 2, Duration.ofSeconds(10)),
                timeout,
                codigo -> limite,
                RELOGIO,
                esperas::add,
                threads);
    }

    private static ConectorDeFonte conector(Supplier<DadoBruto> busca) {
        return new ConectorDeFonte() {
            @Override
            public String codigo() {
                return "falso";
            }

            @Override
            public DadoBruto buscar(ContextoDeColeta contexto) {
                return busca.get();
            }
        };
    }

    private static ContextoDeColeta contexto() {
        var fonte = new FonteDados(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Fonte",
                TipoDeFonte.OFICIAL,
                null,
                "falso",
                BigDecimal.ONE,
                ModoDeUso.ALIMENTA_RELATORIO,
                true,
                List.of(Duration.ofHours(24)));
        var partida = new PartidaParaColeta(UUID.randomUUID(), Instant.now(), UUID.randomUUID(), "Adv", true);
        return new ContextoDeColeta(fonte.clubeId(), fonte, partida, Duration.ofHours(24));
    }

    @Test
    void sucessoNaPrimeira() {
        var r = executor(Duration.ofSeconds(1)).executar(conector(() -> DADO), contexto());
        assertThat(r.sucesso()).isTrue();
        assertThat(r.tentativas()).isEqualTo(1);
        assertThat(r.dado()).isEqualTo(DADO);
        assertThat(esperas).containsOnly(Duration.ZERO);
    }

    @Test
    void tentaDeNovoComEsperaCrescenteEConsegue() {
        var chamadas = new AtomicInteger();
        var r = executor(Duration.ofSeconds(1))
                .executar(
                        conector(() -> {
                            if (chamadas.incrementAndGet() < 3) {
                                throw new IllegalStateException("instável");
                            }
                            return DADO;
                        }),
                        contexto());
        assertThat(r.sucesso()).isTrue();
        assertThat(r.tentativas()).isEqualTo(3);
        assertThat(esperas).filteredOn(d -> !d.isZero()).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

    @Test
    void desisteDepoisDoLimiteDeTentativas() {
        var chamadas = new AtomicInteger();
        var r = executor(Duration.ofSeconds(1))
                .executar(
                        conector(() -> {
                            chamadas.incrementAndGet();
                            throw new IllegalStateException("fora do ar");
                        }),
                        contexto());
        assertThat(r.sucesso()).isFalse();
        assertThat(r.tentativas()).isEqualTo(3);
        assertThat(chamadas).hasValue(3);
        assertThat(r.erro()).isEqualTo("IllegalStateException: fora do ar");
    }

    @Test
    void recusaNaoSeRepete() {
        var chamadas = new AtomicInteger();
        var r = executor(Duration.ofSeconds(1))
                .executar(
                        conector(() -> {
                            chamadas.incrementAndGet();
                            throw new ColetaRecusadaException("credencial inválida");
                        }),
                        contexto());
        assertThat(r.sucesso()).isFalse();
        assertThat(chamadas).hasValue(1);
    }

    @Test
    void timeoutContaComoFalhaETentaDeNovo() {
        var r = executor(Duration.ofMillis(50))
                .executar(
                        conector(() -> {
                            try {
                                Thread.sleep(Duration.ofSeconds(5));
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                            return DADO;
                        }),
                        contexto());
        assertThat(r.sucesso()).isFalse();
        assertThat(r.tentativas()).isEqualTo(3);
        assertThat(r.erro()).contains("TempoEsgotadoException", "50 ms");
    }

    @Test
    void conectorSemDadoEFalha() {
        var r = executor(Duration.ofSeconds(1)).executar(conector(() -> null), contexto());
        assertThat(r.sucesso()).isFalse();
        assertThat(r.erro()).contains("não devolveu dado");
    }

    @Test
    void respeitaOLimiteDeRequisicoes() {
        limite = new LimiteDeRequisicoes(1, Duration.ofMinutes(1));
        var executor = executor(Duration.ofSeconds(1));
        executor.executar(conector(() -> DADO), contexto());
        executor.executar(conector(() -> DADO), contexto());
        // O relógio está parado: a segunda chamada espera a janela inteira.
        assertThat(esperas).containsExactly(Duration.ZERO, Duration.ofMinutes(1));
    }

    @Test
    void erroLongoECortado() {
        String longa = "x".repeat(1000);
        var r = executor(Duration.ofSeconds(1))
                .executar(
                        conector(() -> {
                            throw new ColetaRecusadaException(longa);
                        }),
                        contexto());
        assertThat(r.erro()).hasSize(ExecutorDeConector.TAMANHO_MAXIMO_DO_ERRO);
    }
}
