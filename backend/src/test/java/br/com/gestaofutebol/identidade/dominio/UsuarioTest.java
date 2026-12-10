package br.com.gestaofutebol.identidade.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class UsuarioTest {

    private static final UUID CLUBE = UUID.randomUUID();

    @Test
    void normalizaEmailParaMinusculasSemEspacos() {
        Usuario u = Usuario.novo(CLUBE, "Ana", "  Ana.Silva@Clube.COM ", "hash", Perfil.MEDICO);
        assertThat(u.email()).isEqualTo("ana.silva@clube.com");
        assertThat(u.ativo()).isTrue();
    }

    @Test
    void exigeCamposObrigatorios() {
        assertThatThrownBy(() -> Usuario.novo(CLUBE, " ", "a@b.c", "hash", Perfil.GESTOR))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Usuario.novo(CLUBE, "Ana", " ", "hash", Perfil.GESTOR))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Usuario.novo(CLUBE, "Ana", "a@b.c", "", Perfil.GESTOR))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Usuario.novo(CLUBE, "Ana", "a@b.c", "hash", null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Usuario.novo(null, "Ana", "a@b.c", "hash", Perfil.GESTOR))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void toStringNaoExpoeHashNemEmail() {
        Usuario u = Usuario.novo(CLUBE, "Ana", "ana@clube.com", "{bcrypt}$2a$10$segredo", Perfil.GESTOR);
        assertThat(u.toString()).doesNotContain("segredo", "ana@clube.com");
    }
}
