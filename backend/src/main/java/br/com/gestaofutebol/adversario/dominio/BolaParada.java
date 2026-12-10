package br.com.gestaofutebol.adversario.dominio;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Bola parada do adversário (T027, ADR 0015), por item: cada um tem dado ou "sem dado" com o motivo,
 * nunca estimativa. Pênaltis vêm dos eventos dos jogos que a fonte entrega; faltas e escanteios por
 * jogador só existem em provedor de eventos detalhados, que o clube ainda não tem.
 */
public record BolaParada(Metrica<Penaltis> penaltis, Metrica<Faltas> faltas, Metrica<Escanteios> escanteios) {

    public static final String SEM_PENALTIS =
            "Nenhuma cobrança de pênalti do adversário registrada pelas fontes do clube";
    public static final String SEM_FALTAS =
            "As fontes do clube não entregam as cobranças de falta do adversário (precisa de provedor de eventos detalhados)";
    public static final String SEM_ESCANTEIOS =
            "As fontes do clube não entregam quem cobra e quem finaliza os escanteios do adversário (precisa de provedor de eventos detalhados)";
    public static final String DOSSIE_ANTERIOR = "Dossiê gerado antes da bola parada; gere uma nova versão";

    public BolaParada {
        Objects.requireNonNull(penaltis, "penaltis");
        Objects.requireNonNull(faltas, "faltas");
        Objects.requireNonNull(escanteios, "escanteios");
    }

    /** Versão gravada antes da T027: nada foi calculado. */
    public static BolaParada anterior() {
        return new BolaParada(
                Metrica.semDado(DOSSIE_ANTERIOR), Metrica.semDado(DOSSIE_ANTERIOR), Metrica.semDado(DOSSIE_ANTERIOR));
    }

    /**
     * Pênaltis cobrados pelo adversário na competição.
     *
     * @param cobradores do principal (mais cobranças; no empate, quem cobrou por último) aos alternativos
     */
    public record Penaltis(int cobrancas, int convertidas, List<CobradorDePenalti> cobradores) {

        public Penaltis {
            cobradores = List.copyOf(cobradores);
            if (cobradores.isEmpty() || convertidas < 0 || convertidas > cobrancas) {
                throw new IllegalArgumentException("pênaltis inconsistentes");
            }
        }

        public CobradorDePenalti principal() {
            return cobradores.getFirst();
        }

        public List<CobradorDePenalti> alternativos() {
            return cobradores.subList(1, cobradores.size());
        }
    }

    /** @param fatos os fatos das cobranças dele, na ordem das partidas (mais recente primeiro) */
    public record CobradorDePenalti(String nome, int cobrancas, int convertidas, List<UUID> fatos) {

        public CobradorDePenalti {
            fatos = List.copyOf(fatos);
        }
    }

    /** Estrutura para o provedor de eventos detalhados: quem cobra falta, quantas e quantos gols. */
    public record Faltas(List<CobradorDeFalta> cobradores) {

        public Faltas {
            cobradores = List.copyOf(cobradores);
        }
    }

    public record CobradorDeFalta(String nome, int cobrancas, int gols) {}

    /** Estrutura para o provedor de eventos detalhados: quem cobra, de que lado, e quem finaliza. */
    public record Escanteios(List<CobradorDeEscanteio> cobradores, List<FinalizadorDeEscanteio> finalizadores) {

        public Escanteios {
            cobradores = List.copyOf(cobradores);
            finalizadores = List.copyOf(finalizadores);
        }
    }

    /** @param lado DIREITO ou ESQUERDO, como o provedor informar */
    public record CobradorDeEscanteio(String nome, String lado, int cobrancas) {}

    public record FinalizadorDeEscanteio(String nome, int finalizacoes) {}
}
