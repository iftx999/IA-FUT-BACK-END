package br.com.gestaofutebol.identidade.adaptadores.seguranca;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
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
        @Valid @NotNull Cookie cookie) {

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

    /** @param seguro marca o cookie como Secure (só HTTPS). Desligar apenas no ambiente local. */
    public record Cookie(@NotBlank String nome, boolean seguro) {}
}
