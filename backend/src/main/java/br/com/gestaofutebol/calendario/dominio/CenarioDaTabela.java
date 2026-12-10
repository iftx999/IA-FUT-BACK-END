package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import br.com.gestaofutebol.calendario.dominio.FaixaDePosicoes.Situacao;
import br.com.gestaofutebol.calendario.dominio.SimulacaoDaTabela.JogoRestante;
import br.com.gestaofutebol.calendario.dominio.SimulacaoDaTabela.Pontos;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Cenário do clube na tabela (T033): a posição final que ainda cabe, a situação de cada meta e o que muda com
 * os próximos jogos. Só há o que é matematicamente certo; não existe probabilidade.
 */
public record CenarioDaTabela(FaixaDePosicoes posicaoFinal, List<MetaAvaliada> metas, List<Passo> passos) {

    /**
     * Meta que sai de uma zona da tabela. Zona boa: terminar nela ou acima. Zona de perigo: terminar acima dela.
     */
    public record Meta(Tipo tipo, ZonaDaTabela zona, int limite) {

        public enum Tipo {
            ALCANCAR,
            EVITAR
        }

        static Optional<Meta> de(ZonaDaTabela zona, int times) {
            if (zona.inicio() > times) {
                return Optional.empty();
            }
            if (zona.cor() != CorDaZona.PERIGO) {
                return Optional.of(new Meta(Tipo.ALCANCAR, zona, Math.min(zona.fim(), times)));
            }
            return zona.inicio() == 1 ? Optional.empty() : Optional.of(new Meta(Tipo.EVITAR, zona, zona.inicio() - 1));
        }
    }

    public record MetaAvaliada(Meta meta, Situacao situacao, Pontos pontos) {}

    /**
     * O que acontece se os próximos jogos terminarem assim.
     *
     * @param resultados do ponto de vista do clube, na ordem dos próximos jogos
     * @param situacoes na ordem das metas
     */
    public record Passo(
            List<Resultado> resultados, int pontos, FaixaDePosicoes posicaoFinal, List<Situacao> situacoes) {}

    public CenarioDaTabela {
        metas = List.copyOf(metas);
        passos = List.copyOf(passos);
    }

    public static CenarioDaTabela montar(
            SimulacaoDaTabela simulacao, List<ZonaDaTabela> zonas, int times, Classificacao.Pontuacao pontuacao) {
        FaixaDePosicoes geral = simulacao.faixa(Map.of());
        List<Meta> metas =
                zonas.stream().flatMap(z -> Meta.de(z, times).stream()).toList();
        Map<Integer, Pontos> pontos =
                simulacao.pontosPara(metas.stream().map(Meta::limite).distinct().toList());
        List<Passo> passos = new ArrayList<>();
        for (List<Resultado> resultados :
                sequencias(simulacao.restantesDoClube().size())) {
            Map<UUID, Resultado> fixos = new HashMap<>();
            int total = simulacao.pontosDoClube();
            for (int i = 0; i < resultados.size(); i++) {
                JogoRestante jogo = simulacao.restantesDoClube().get(i);
                fixos.put(jogo.partidaId(), resultados.get(i));
                total += pontuacao.de(resultados.get(i));
            }
            FaixaDePosicoes faixa = simulacao.faixa(fixos);
            passos.add(new Passo(
                    resultados,
                    total,
                    faixa,
                    metas.stream().map(m -> faixa.terminarAte(m.limite())).toList()));
        }
        return new CenarioDaTabela(
                geral,
                metas.stream()
                        .map(m -> new MetaAvaliada(m, geral.terminarAte(m.limite()), pontos.get(m.limite())))
                        .toList(),
                passos);
    }

    /** Os três resultados do próximo jogo e, se houver mais um, vencer ou perder os dois. */
    private static List<List<Resultado>> sequencias(int jogos) {
        List<List<Resultado>> todas = new ArrayList<>();
        if (jogos >= 1) {
            for (Resultado r : Resultado.values()) {
                todas.add(List.of(r));
            }
        }
        if (jogos >= 2) {
            todas.add(Collections.nCopies(2, Resultado.VITORIA));
            todas.add(Collections.nCopies(2, Resultado.DERROTA));
        }
        return todas;
    }
}
