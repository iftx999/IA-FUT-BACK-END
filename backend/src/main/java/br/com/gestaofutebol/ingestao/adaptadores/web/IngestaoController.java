package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.compartilhado.adaptadores.web.PaginaResposta;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.aplicacao.FonteDadosServico;
import br.com.gestaofutebol.ingestao.aplicacao.PermissaoDoCatalogo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Fontes de dados do clube (horários de coleta) e o histórico das coletas. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Ingestão")
class IngestaoController {

    private final FonteDadosServico servico;
    private final PermissaoDoCatalogo permissao;

    IngestaoController(FonteDadosServico servico, PermissaoDoCatalogo permissao) {
        this.servico = servico;
        this.permissao = permissao;
    }

    @Operation(operationId = "listarFontesDeDados", summary = "Fontes de dados do clube (GESTOR e ANALISTA)")
    @GetMapping("/fontes")
    PaginaResposta<FonteDadosResposta> listar(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        var inclusoes = servico.inclusoes();
        return PaginaResposta.de(
                Pagina.de(servico.listar(), new PedidoPagina(pagina, tamanho)),
                f -> FonteDadosResposta.de(f, inclusoes.get(f.id())));
    }

    @Operation(operationId = "listarConectores", summary = "Códigos dos conectores instalados (GESTOR e ANALISTA)")
    @GetMapping("/fontes/conectores")
    List<String> conectores() {
        return servico.conectoresDisponiveis();
    }

    @Operation(
            operationId = "cadastrarFonteDeDados",
            summary = "Adiciona uma fonte ao catálogo do clube (perfis da regra do clube; padrão GESTOR e ANALISTA)."
                    + " O conector confere a URL; peso e modo vazios assumem o padrão do tipo")
    @PostMapping("/fontes")
    ResponseEntity<FonteDadosResposta> cadastrar(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FonteDadosRequisicao requisicao) {
        UUID usuario = UUID.fromString(jwt.getSubject());
        var fonte = servico.cadastrar(
                requisicao.paraDados(), usuario, Boolean.TRUE.equals(requisicao.direitoDeColetaConfirmado()));
        return ResponseEntity.created(URI.create("/api/v1/fontes/" + fonte.id()))
                .body(FonteDadosResposta.de(fonte, servico.inclusoes().get(fonte.id())));
    }

    @Operation(
            operationId = "obterCatalogoDeFontes",
            summary = "Quem pode adicionar fontes, padrões por tipo (peso e modo) e conectores instalados")
    @GetMapping("/fontes/catalogo")
    CatalogoDeFontesResposta catalogo(Authentication autenticacao) {
        return CatalogoDeFontesResposta.de(servico.catalogo(permissao.podeAdicionar(autenticacao)));
    }

    @Operation(
            operationId = "alterarQuemAdicionaFontes",
            summary = "Define quem pode adicionar fontes ao catálogo do clube (GESTOR)")
    @PutMapping("/fontes/catalogo/quem-adiciona")
    CatalogoDeFontesResposta alterarQuemAdiciona(
            @AuthenticationPrincipal Jwt jwt,
            Authentication autenticacao,
            @Valid @RequestBody QuemAdicionaFontesRequisicao requisicao) {
        servico.alterarQuemAdiciona(requisicao.quemAdiciona(), UUID.fromString(jwt.getSubject()));
        return CatalogoDeFontesResposta.de(servico.catalogo(permissao.podeAdicionar(autenticacao)));
    }

    @Operation(
            operationId = "atualizarFonteDeDados",
            summary = "Altera a fonte: horários de coleta, peso, modo de uso, ativa (GESTOR)")
    @PutMapping("/fontes/{id}")
    FonteDadosResposta atualizar(@PathVariable UUID id, @Valid @RequestBody FonteDadosRequisicao requisicao) {
        var fonte = servico.atualizar(id, requisicao.paraDados());
        return FonteDadosResposta.de(fonte, servico.inclusoes().get(fonte.id()));
    }

    @Operation(operationId = "listarColetas", summary = "Coletas do clube, da mais recente (GESTOR e ANALISTA)")
    @GetMapping("/coletas")
    PaginaResposta<ColetaResposta> coletas(
            @RequestParam(required = false) UUID fonteId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PedidoPagina.TAMANHO_MAXIMO) int tamanho) {
        return PaginaResposta.de(servico.coletas(fonteId, new PedidoPagina(pagina, tamanho)), ColetaResposta::de);
    }
}
