package br.com.gestaofutebol.identidade.adaptadores.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Encaminha falhas de autenticação (401) e de autorização (403) dos filtros de segurança para o
 * tratador global, para que saiam no mesmo formato Problem Details das demais respostas de erro.
 */
class RespostasDeSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final HandlerExceptionResolver resolvedor;

    RespostasDeSeguranca(HandlerExceptionResolver resolvedor) {
        this.resolvedor = resolvedor;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException excecao) {
        resolvedor.resolveException(request, response, null, excecao);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException excecao) {
        resolvedor.resolveException(request, response, null, excecao);
    }
}
