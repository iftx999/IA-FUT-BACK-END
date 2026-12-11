package br.com.gestaofutebol.compartilhado.adaptadores.web;

import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.aplicacao.SemContextoDeClubeException;
import br.com.gestaofutebol.compartilhado.aplicacao.ServicoExternoException;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import br.com.gestaofutebol.identidade.aplicacao.CredenciaisInvalidasException;
import br.com.gestaofutebol.identidade.aplicacao.EmailIndisponivelException;
import br.com.gestaofutebol.identidade.aplicacao.LinkInvalidoException;
import br.com.gestaofutebol.identidade.aplicacao.MuitasTentativasException;
import br.com.gestaofutebol.identidade.aplicacao.SegundoFatorIndisponivelException;
import br.com.gestaofutebol.identidade.aplicacao.SegundoFatorRecusadoException;
import br.com.gestaofutebol.identidade.aplicacao.SessaoInvalidaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converte exceções em respostas no formato Problem Details (RFC 9457). Exceções do Spring MVC são
 * tratadas pela classe base; as não previstas viram 500 sem expor detalhes internos.
 */
@RestControllerAdvice
public class TratadorGlobalDeErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratadorGlobalDeErros.class);

    @ExceptionHandler({AuthenticationException.class, CredenciaisInvalidasException.class})
    ResponseEntity<ProblemDetail> naoAutenticado(RuntimeException ex) {
        String detalhe = ex instanceof CredenciaisInvalidasException
                ? ex.getMessage()
                : "Autenticação ausente, inválida ou expirada.";
        return naoAutenticado(detalhe);
    }

    /** Senha certa, falta o código (T041). O login usa {@code segundoFator} para pedi-lo. */
    @ExceptionHandler(SegundoFatorRecusadoException.class)
    ResponseEntity<ProblemDetail> segundoFatorRecusado(SegundoFatorRecusadoException ex) {
        ResponseEntity<ProblemDetail> resposta = naoAutenticado(ex.getMessage());
        resposta.getBody().setProperty("segundoFator", ex.motivo().name());
        return resposta;
    }

    @ExceptionHandler(SegundoFatorIndisponivelException.class)
    ProblemDetail segundoFatorIndisponivel(SegundoFatorIndisponivelException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        problema.setTitle("Verificação indisponível");
        return problema;
    }

    @ExceptionHandler(SessaoInvalidaException.class)
    ResponseEntity<ProblemDetail> sessaoInvalida(SessaoInvalidaException ex) {
        return naoAutenticado(ex.getMessage());
    }

    /** Token válido mas sem clube: nenhum dado de negócio é devolvido. */
    @ExceptionHandler(SemContextoDeClubeException.class)
    ProblemDetail semClube(SemContextoDeClubeException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problema.setTitle("Acesso negado");
        return problema;
    }

    /** Regra de domínio violada (ex.: campo inválido que passou pela validação da borda). */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail requisicaoInvalida(IllegalArgumentException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problema.setTitle("Requisição inválida");
        return problema;
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail acessoNegado(AccessDeniedException ex) {
        ProblemDetail problema =
                ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Seu perfil não tem acesso a este recurso.");
        problema.setTitle("Acesso negado");
        return problema;
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RuntimeException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("Não encontrado");
        return problema;
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problema.setTitle("Conflito");
        return problema;
    }

    /** Limite de tentativas (T037). O Retry-After diz em quantos segundos tentar de novo. */
    @ExceptionHandler(MuitasTentativasException.class)
    ResponseEntity<ProblemDetail> muitasTentativas(MuitasTentativasException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problema.setTitle("Muitas tentativas");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(
                        HttpHeaders.RETRY_AFTER,
                        String.valueOf(Math.max(1, ex.espera().toSeconds())))
                .body(problema);
    }

    @ExceptionHandler(LinkInvalidoException.class)
    ProblemDetail linkInvalido(LinkInvalidoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.GONE, ex.getMessage());
        problema.setTitle("Link inválido");
        return problema;
    }

    @ExceptionHandler(EmailIndisponivelException.class)
    ProblemDetail emailIndisponivel(EmailIndisponivelException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        problema.setTitle("E-mail indisponível");
        return problema;
    }

    /** A resposta do LLM falhou na validação: nada foi publicado (T021, T025). */
    @ExceptionHandler(RespostaDaIaRejeitadaException.class)
    ProblemDetail respostaDaIaRejeitada(RespostaDaIaRejeitadaException ex) {
        log.warn("Resposta da IA rejeitada: {}", ex.getMessage());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_GATEWAY, "A IA não produziu um texto que passasse na validação. Nada foi publicado.");
        problema.setTitle("Resposta da IA rejeitada");
        return problema;
    }

    @ExceptionHandler(IaIndisponivelException.class)
    ProblemDetail iaIndisponivel(IaIndisponivelException ex) {
        log.warn("Serviço de IA indisponível: {}", ex.getMessage());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, "O serviço de IA está indisponível. Tente de novo em instantes.");
        problema.setTitle("Serviço de IA indisponível");
        return problema;
    }

    @ExceptionHandler(ServicoExternoException.class)
    ProblemDetail servicoExterno(ServicoExternoException ex) {
        log.warn("Fonte externa: {}", ex.getMessage());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());
        problema.setTitle("Fonte externa indisponível");
        return problema;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail erroInesperado(Exception ex) {
        log.error("Erro inesperado", ex);
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno. Informe o identificador de correlação ao suporte.");
        problema.setTitle("Erro interno");
        return problema;
    }

    private static ResponseEntity<ProblemDetail> naoAutenticado(String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detalhe);
        problema.setTitle("Não autenticado");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problema);
    }
}
