package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuários")
@PreAuthorize("hasRole('GESTOR')")
class UsuarioController {

    private final ConsultaUsuarios consulta;

    UsuarioController(ConsultaUsuarios consulta) {
        this.consulta = consulta;
    }

    @Operation(operationId = "listarUsuarios", summary = "Lista os usuários (somente GESTOR)")
    @GetMapping
    PaginaResposta<UsuarioResposta> listar(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(consulta.listar(new PedidoPagina(pagina, tamanho)), UsuarioResposta::de);
    }

    @Operation(
            operationId = "obterUsuario",
            summary = "Detalhe de um usuário do clube (somente GESTOR). Usuário de outro clube devolve 404.")
    @GetMapping("/{id}")
    UsuarioResposta porId(@PathVariable UUID id) {
        return UsuarioResposta.de(consulta.porId(id));
    }
}
