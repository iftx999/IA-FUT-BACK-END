package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.ingestao.dominio.LimiteDeRequisicoes;
import br.com.gestaofutebol.ingestao.dominio.PoliticaDeNovaTentativa;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;

/**
 * Chama um conector com limite de requisições, timeout e novas tentativas com espera crescente. Não
 * lança exceção: devolve o dado ou a descrição da última falha.
 */
public final class ExecutorDeConector {

    /** Pausa entre tentativas e até abrir vaga no limite. Nos testes, não dorme de verdade. */
    @FunctionalInterface
    public interface Espera {

        void esperar(Duration duracao) throws InterruptedException;

        static Espera real() {
            return duracao -> {
                if (!duracao.isZero() && !duracao.isNegative()) {
                    Thread.sleep(duracao);
                }
            };
        }
    }

    public record Resultado(DadoBruto dado, int tentativas, String erro) {

        public boolean sucesso() {
            return dado != null;
        }
    }

    static final int TAMANHO_MAXIMO_DO_ERRO = 300;

    private final PoliticaDeNovaTentativa politica;
    private final Duration timeout;
    private final Function<String, LimiteDeRequisicoes> limites;
    private final Clock relogio;
    private final Espera espera;
    private final ExecutorService chamadas;

    /**
     * @param limites limite de requisições por código de conector (o mesmo objeto a cada chamada)
     * @param chamadas onde a chamada ao conector roda, para poder ser abandonada no timeout
     */
    public ExecutorDeConector(
            PoliticaDeNovaTentativa politica,
            Duration timeout,
            Function<String, LimiteDeRequisicoes> limites,
            Clock relogio,
            Espera espera,
            ExecutorService chamadas) {
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout inválido");
        }
        this.politica = Objects.requireNonNull(politica);
        this.timeout = timeout;
        this.limites = Objects.requireNonNull(limites);
        this.relogio = Objects.requireNonNull(relogio);
        this.espera = Objects.requireNonNull(espera);
        this.chamadas = Objects.requireNonNull(chamadas);
    }

    public Resultado executar(ConectorDeFonte conector, ContextoDeColeta contexto) {
        LimiteDeRequisicoes limite = limites.apply(conector.codigo());
        int feitas = 0;
        try {
            while (true) {
                feitas++;
                espera.esperar(limite.reservar(Instant.now(relogio)));
                try {
                    return new Resultado(comTimeout(conector, contexto), feitas, null);
                } catch (RuntimeException falha) {
                    if (!politica.podeTentarDeNovo(feitas, falha)) {
                        return new Resultado(null, feitas, descrever(falha));
                    }
                    espera.esperar(politica.esperaApos(feitas));
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Resultado(null, feitas, "coleta interrompida");
        }
    }

    private DadoBruto comTimeout(ConectorDeFonte conector, ContextoDeColeta contexto) throws InterruptedException {
        Future<DadoBruto> chamada = chamadas.submit(() -> conector.buscar(contexto));
        try {
            DadoBruto dado = chamada.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (dado == null) {
                throw new IllegalStateException("o conector não devolveu dado");
            }
            return dado;
        } catch (TimeoutException e) {
            chamada.cancel(true);
            throw new TempoEsgotadoException(timeout);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException falha) {
                throw falha;
            }
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            chamada.cancel(true);
            throw e;
        }
    }

    static String descrever(RuntimeException falha) {
        String mensagem = falha.getMessage() == null
                ? falha.getClass().getSimpleName()
                : falha.getClass().getSimpleName() + ": " + falha.getMessage();
        return mensagem.length() <= TAMANHO_MAXIMO_DO_ERRO ? mensagem : mensagem.substring(0, TAMANHO_MAXIMO_DO_ERRO);
    }

    /** O conector não respondeu a tempo. Pode tentar de novo. */
    public static final class TempoEsgotadoException extends RuntimeException {

        TempoEsgotadoException(Duration timeout) {
            super("sem resposta em " + timeout.toMillis() + " ms");
        }
    }
}
