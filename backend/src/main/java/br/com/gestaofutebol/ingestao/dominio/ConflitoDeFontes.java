package br.com.gestaofutebol.ingestao.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Um dado da partida veio diferente de duas fontes, de uma fonte e da tabela oficial, ou de uma fonte e
 * do lançamento manual (T015). Vai para a fila {@code gf.ingestao.conflitos} e vira o alerta "fontes em
 * conflito" (T018), e para a revisão do analista (T019). Quem detecta publica com o {@code
 * PublicadorDeEventos}, na transação do dado (docs/03-coleta-e-verificacao.md).
 *
 * @param dado o que diverge, em texto curto (ex.: "placar", "cartões de Fulano")
 * @param partida descrição da partida para quem lê o alerta (ex.: "Clube x Rival, 12/12")
 * @param valores o valor de cada fonte; "Tabela oficial" também conta como fonte
 */
public record ConflitoDeFontes(
        UUID eventoId,
        UUID clubeId,
        UUID partidaId,
        String partida,
        String dado,
        List<Valor> valores,
        Instant ocorridoEm)
        implements EventoDeIntegracao {

    public static final String NOME = "coleta.conflito";

    @Override
    public String nomeDoEvento() {
        return NOME;
    }

    public record Valor(String fonte, String valor) {}

    public ConflitoDeFontes {
        Objects.requireNonNull(eventoId);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(partidaId);
        Objects.requireNonNull(dado);
        valores = List.copyOf(valores);
        if (valores.size() < 2) {
            throw new IllegalArgumentException("conflito precisa de ao menos dois valores");
        }
    }
}
