package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T028: gestor, comissão e analista leem sempre; os demais, só se o clube liberar. */
class AcessoAoRelatorioTest {

    @Test
    void padrao_so_os_tres_de_sempre() {
        assertThat(Set.of(Perfil.values()))
                .filteredOn(AcessoAoRelatorio.PADRAO::permite)
                .containsExactlyInAnyOrder(Perfil.GESTOR, Perfil.COMISSAO_TECNICA, Perfil.ANALISTA);
    }

    @Test
    void liberar_o_medico_nao_libera_a_preparacao() {
        var acesso = new AcessoAoRelatorio(Set.of(Perfil.MEDICO));
        assertThat(acesso.permite(Perfil.MEDICO)).isTrue();
        assertThat(acesso.permite(Perfil.PREPARACAO_FISICA)).isFalse();
        assertThat(acesso.permite(Perfil.COMISSAO_TECNICA)).isTrue();
    }

    @Test
    void quem_le_sempre_nao_entra_na_regra() {
        assertThatThrownBy(() -> new AcessoAoRelatorio(Set.of(Perfil.COMISSAO_TECNICA)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
