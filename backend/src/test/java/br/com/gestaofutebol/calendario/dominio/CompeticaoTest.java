package br.com.gestaofutebol.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.clube.dominio.Serie;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CompeticaoTest {

    private final UUID clube = UUID.randomUUID();

    @Test
    void validaNomeETemporadaESerieEhOpcional() {
        Competicao c = Competicao.nova(clube, "  Copa do Brasil ", null, 2027, TipoCompeticao.MATA_MATA);
        assertThat(c.nome()).isEqualTo("Copa do Brasil");
        assertThat(c.serieOpcional()).isEmpty();
        assertThat(Competicao.nova(clube, "Brasileirão", Serie.A, 2027, TipoCompeticao.PONTOS_CORRIDOS)
                        .nomeBusca())
                .isEqualTo("brasileirao");

        assertThatThrownBy(() -> Competicao.nova(clube, " ", null, 2027, TipoCompeticao.MATA_MATA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Competicao.nova(clube, "X", null, 1800, TipoCompeticao.MATA_MATA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rodadaComecaEmUmEDescricaoEmBrancoViraNula() {
        Competicao c = Competicao.nova(clube, "Copa", null, 2027, TipoCompeticao.MATA_MATA);
        assertThat(Rodada.nova(c, 1, "  ").descricao()).isNull();
        assertThat(Rodada.nova(c, 3, " Final ").descricao()).isEqualTo("Final");
        assertThatThrownBy(() -> Rodada.nova(c, 0, null)).isInstanceOf(IllegalArgumentException.class);
    }
}
