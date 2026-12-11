package br.com.gestaofutebol.identidade.adaptadores.seguranca;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuração de autenticação ({@code gf.seguranca.*}). O segredo do JWT vem do ambiente
 * ({@code JWT_SEGREDO}) e não tem valor padrão fora do perfil local.
 */
@Validated
@ConfigurationProperties("gf.seguranca")
public record PropriedadesSeguranca(
        @Valid @NotNull Jwt jwt,
        @NotNull Duration duracaoAcesso,
        @NotNull Duration duracaoRenovacao,
        @Valid @NotNull Cookie cookie,
        @NotNull Integer senhaTamanhoMinimo,
        @Valid @NotNull Acesso acesso,
        @Valid @NotNull SegundoFator segundoFator) {

    /** Validade dos links, limites de tentativas e intervalo da limpeza (T037). */
    public record Acesso(
            @NotNull Duration validadeDoConvite,
            @NotNull Duration validadeDaRecuperacao,
            @NotNull Limite senha,
            @NotNull Limite recuperacao,
            @NotNull Limite convite,
            @NotNull Limite codigo,
            @NotNull Duration limpeza) {}

    public record Limite(int maximo, Duration janela) {}

    /** @param segredo chave HMAC-SHA256, no mínimo 32 caracteres (256 bits). */
    public record Jwt(
            @NotBlank @Size(min = 32, message = "deve ter pelo menos 32 caracteres")
            String segredo,

            @NotBlank String emissor) {

        @Override
        public String toString() {
            return "Jwt[emissor=" + emissor + "]";
        }
    }

    /**
     * Verificação em duas etapas (T041).
     *
     * @param chave cifra os segredos no banco; vazia desliga o recurso, e trocar invalida quem já ativou
     * @param perfisObrigatorios perfis que só usam o sistema com a verificação ativa
     */
    public record SegundoFator(
            String chave,
            Set<Perfil> perfisObrigatorios,
            @NotBlank String emissor) {

        static final int CHAVE_MINIMA = 32;

        public SegundoFator {
            chave = chave == null ? "" : chave.strip();
            perfisObrigatorios = perfisObrigatorios == null ? Set.of() : Set.copyOf(perfisObrigatorios);
            if (!chave.isEmpty() && chave.length() < CHAVE_MINIMA) {
                throw new IllegalArgumentException(
                        "SEGUNDO_FATOR_CHAVE precisa de pelo menos " + CHAVE_MINIMA + " caracteres");
            }
        }

        @Override
        public String toString() {
            return "SegundoFator[perfisObrigatorios=" + perfisObrigatorios + "]";
        }
    }

    /** @param seguro marca o cookie como Secure (só HTTPS). Desligar apenas no ambiente local. */
    public record Cookie(@NotBlank String nome, boolean seguro) {}
}
