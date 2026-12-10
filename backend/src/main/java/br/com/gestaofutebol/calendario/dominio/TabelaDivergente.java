package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A tabela calculada não bate com a classificação oficial de uma fonte (T015). Vira o alerta "fontes em
 * conflito" para o analista, com as posições e os pontos diferentes. Publicado uma vez por divergência
 * nova (a mesma diferença numa nova coleta não repete).
 *
 * @param diferencas descrição de cada time que diverge (ex.: "Grêmio: 4º com 55 pts (34 j) na
 *     calculada, 3º com 58 pts (35 j) na oficial")
 */
public record TabelaDivergente(
        UUID eventoId,
        UUID clubeId,
        UUID competicaoId,
        String competicao,
        String fonte,
        String chave,
        List<String> diferencas,
        Instant ocorridoEm)
        implements EventoDeIntegracao {

    public static final String NOME = "calendario.tabela-divergente";

    public TabelaDivergente {
        diferencas = List.copyOf(diferencas);
    }

    @Override
    public String nomeDoEvento() {
        return NOME;
    }
}
