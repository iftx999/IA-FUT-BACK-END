package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.aplicacao.GestaoDeUsuarios;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuários")
@PreAuthorize("hasRole('GESTOR')")
class UsuarioController {

    private final GestaoDeUsuarios gestao;

    UsuarioController(GestaoDeUsuarios gestao) {
        this.gestao = gestao;
    }

    @Operation(operationId = "listarUsuarios", summary = "Lista os usuários, inclusive inativos (somente GESTOR)")
    @GetMapping
    PaginaResposta<UsuarioDoClubeResposta> listar(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(gestao.listar(new PedidoPagina(pagina, tamanho)), UsuarioDoClubeResposta::de);
    }

    @Operation(
            operationId = "obterUsuario",
            summary = "Detalhe de um usuário do clube (somente GESTOR). Usuário de outro clube devolve 404.")
    @GetMapping("/{id}")
    UsuarioDoClubeResposta porId(@PathVariable UUID id) {
        return UsuarioDoClubeResposta.de(gestao.porId(id));
    }

    @Operation(
            operationId = "convidarUsuario",
            summary = "Convidar uma pessoa para o clube (somente GESTOR)",
            description =
                    "Ela recebe por e-mail um link de uso único para definir a senha. O link nunca volta na resposta.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ConviteResposta convidar(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ConvidarUsuarioRequisicao requisicao) {
        return ConviteResposta.de(
                gestao.convidar(autor(jwt), requisicao.nome(), requisicao.email(), requisicao.perfil()));
    }

    @Operation(
            operationId = "reenviarConvite",
            summary = "Mandar um convite novo; o anterior deixa de valer (somente GESTOR)")
    @PostMapping("/{id}/convite")
    ConviteResposta reenviar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ConviteResposta.de(gestao.reenviarConvite(autor(jwt), id));
    }

    @Operation(
            operationId = "atualizarUsuario",
            summary = "Mudar nome e perfil (somente GESTOR)",
            description = "Mudança de perfil encerra as sessões da pessoa. Ninguém muda o próprio perfil.")
    @PutMapping("/{id}")
    UsuarioDoClubeResposta atualizar(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody AtualizarUsuarioRequisicao requisicao) {
        return UsuarioDoClubeResposta.de(gestao.atualizar(autor(jwt), id, requisicao.nome(), requisicao.perfil()));
    }

    @Operation(operationId = "desativarUsuario", summary = "Encerrar o acesso ou cancelar o convite (somente GESTOR)")
    @PostMapping("/{id}/desativar")
    UsuarioDoClubeResposta desativar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return UsuarioDoClubeResposta.de(gestao.desativar(autor(jwt), id));
    }

    @Operation(
            operationId = "reativarUsuario",
            summary = "Devolver o acesso (somente GESTOR). Quem nunca definiu a senha recebe um convite novo.")
    @PostMapping("/{id}/reativar")
    ConviteResposta reativar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ConviteResposta.de(gestao.reativar(autor(jwt), id));
    }

    @Operation(
            operationId = "removerDuasEtapasDoUsuario",
            summary = "Remover a verificação em duas etapas de quem perdeu o celular (somente GESTOR)",
            description = "Encerra as sessões da pessoa, que volta a entrar só com a senha. Ninguém remove a própria.")
    @PostMapping("/{id}/remover-duas-etapas")
    UsuarioDoClubeResposta removerDuasEtapas(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return UsuarioDoClubeResposta.de(gestao.removerDuasEtapas(autor(jwt), id));
    }

    @Operation(
            operationId = "listarHistoricoDoUsuario",
            summary = "Quem mudou o quê no acesso desta pessoa, do mais novo para o mais antigo (somente GESTOR)")
    @GetMapping("/{id}/historico")
    List<EventoDeUsuarioResposta> historico(@PathVariable UUID id) {
        return gestao.historico(id).stream().map(EventoDeUsuarioResposta::de).toList();
    }

    private static UUID autor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
