package br.com.gestaofutebol.identidade.adaptadores.seguranca;

import br.com.gestaofutebol.identidade.aplicacao.PoliticaDeAcesso;
import br.com.gestaofutebol.identidade.aplicacao.PoliticaDeSessao;
import br.com.gestaofutebol.identidade.aplicacao.PoliticaDoSegundoFator;
import br.com.gestaofutebol.identidade.dominio.LimiteDeTentativas;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.PoliticaDeSenha;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Autenticação por JWT (HS256) e autorização por perfil. Regras de acesso por rota ficam centralizadas
 * aqui; regras mais finas usam {@code @PreAuthorize} nos casos de uso ou controllers.
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(PropriedadesSeguranca.class)
class ConfiguracaoSeguranca {

    static final String CLAIM_PERFIL = "perfil";
    private static final String[] PERFIS =
            Arrays.stream(Perfil.values()).map(Perfil::name).toArray(String[]::new);

    /** Fora do comando de terminal (T038), que não tem servidor web. */
    @Bean
    @ConditionalOnWebApplication
    SecurityFilterChain cadeiaDeSeguranca(
            HttpSecurity http,
            JwtDecoder decodificador,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolvedor) {
        var respostas = new RespostasDeSeguranca(resolvedor);
        http.csrf(csrf -> csrf.disable()) // API sem sessão; o cookie de renovação é SameSite=Strict
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable())
                .authorizeHttpRequests(auth -> auth.requestMatchers(
                                HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/renovar", "/api/v1/auth/sair")
                        .permitAll()
                        // Convite e recuperação de senha (T037): quem chama ainda não tem sessão.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/senha/esqueci",
                                "/api/v1/auth/senha/link",
                                "/api/v1/auth/senha/definir")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/senha/politica")
                        .permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**")
                        .permitAll()
                        .requestMatchers("/api/v1/docs", "/api/v1/docs/**", "/api/v1/swagger-ui.html", "/swagger-ui/**")
                        .permitAll()
                        // Retornos da Meta (T031): sem login; o controller confere a assinatura de cada um.
                        .requestMatchers("/api/v1/whatsapp/webhook")
                        .permitAll()
                        .requestMatchers("/error")
                        .permitAll()
                        .requestMatchers("/api/v1/usuarios", "/api/v1/usuarios/**")
                        .hasRole("GESTOR")
                        // Métricas da aplicação (T019): monitoramento, não tela.
                        .requestMatchers("/actuator/metrics", "/actuator/metrics/**")
                        .hasRole("GESTOR")
                        // O que a sessão sem perfil alcança: ativar a verificação em duas etapas (T041).
                        .requestMatchers("/api/v1/me", "/api/v1/me/segundo-fator", "/api/v1/me/segundo-fator/**")
                        .authenticated()
                        .anyRequest()
                        .hasAnyRole(PERFIS))
                .oauth2ResourceServer(
                        o -> o.jwt(j -> j.decoder(decodificador).jwtAuthenticationConverter(conversorDePerfil()))
                                .authenticationEntryPoint(respostas)
                                .accessDeniedHandler(respostas))
                .exceptionHandling(e -> e.authenticationEntryPoint(respostas).accessDeniedHandler(respostas));
        return http.build();
    }

    private static JwtAuthenticationConverter conversorDePerfil() {
        var autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName(CLAIM_PERFIL);
        autoridades.setAuthorityPrefix("ROLE_");
        var conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(autoridades);
        return conversor;
    }

    @Bean
    SecretKey chaveJwt(PropriedadesSeguranca propriedades) {
        byte[] bytes = propriedades.jwt().segredo().getBytes(StandardCharsets.UTF_8);
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder codificadorJwt(SecretKey chave) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave));
    }

    @Bean
    JwtDecoder decodificadorJwt(SecretKey chave, PropriedadesSeguranca propriedades) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(chave)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtIssuerValidator(propriedades.jwt().emissor())));
        return decodificador;
    }

    /** Hash forte com algoritmo identificado no prefixo (bcrypt por padrão), permitindo migrar depois. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    PoliticaDeSessao politicaDeSessao(PropriedadesSeguranca propriedades) {
        return new PoliticaDeSessao(propriedades.duracaoAcesso(), propriedades.duracaoRenovacao());
    }

    @Bean
    PoliticaDeSenha politicaDeSenha(PropriedadesSeguranca propriedades) {
        return new PoliticaDeSenha(propriedades.senhaTamanhoMinimo());
    }

    @Bean
    PoliticaDeAcesso politicaDeAcesso(PropriedadesSeguranca propriedades) {
        var acesso = propriedades.acesso();
        return new PoliticaDeAcesso(
                acesso.validadeDoConvite(),
                acesso.validadeDaRecuperacao(),
                limite(acesso.senha()),
                limite(acesso.recuperacao()),
                limite(acesso.convite()),
                limite(acesso.codigo()));
    }

    @Bean
    PoliticaDoSegundoFator politicaDoSegundoFator(PropriedadesSeguranca propriedades) {
        var segundoFator = propriedades.segundoFator();
        return new PoliticaDoSegundoFator(
                !segundoFator.chave().isEmpty(), segundoFator.perfisObrigatorios(), segundoFator.emissor());
    }

    private static LimiteDeTentativas limite(PropriedadesSeguranca.Limite limite) {
        return new LimiteDeTentativas(limite.maximo(), limite.janela());
    }
}
