package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.aplicacao.ClubePelaFonte;
import br.com.gestaofutebol.importacao.aplicacao.ElencoPelaFonte;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Montar o clube a partir da fonte (T035) e o elenco sugerido por ela (T036). Consultas vão na hora à
 * API-Football (com cache).
 */
@RestController
@RequestMapping("/api/v1/clube-pela-fonte")
@Tag(name = "Clube pela fonte")
@Validated
class ClubePelaFonteController {

    private final ClubePelaFonte servico;
    private final ElencoPelaFonte elenco;

    ClubePelaFonteController(ClubePelaFonte servico, ElencoPelaFonte elenco) {
        this.servico = servico;
        this.elenco = elenco;
    }

    @Operation(
            operationId = "obterVinculoComAFonte",
            summary = "Equipe da fonte ligada ao clube e as competições vinculadas (GESTOR e ANALISTA)")
    @GetMapping
    VinculoComAFonteResposta vinculo() {
        return VinculoComAFonteResposta.de(servico.vinculo());
    }

    @Operation(
            operationId = "buscarEquipesNaFonte",
            summary = "Equipes da fonte pelo nome, com país e homônimos (GESTOR e ANALISTA). 3 letras ou mais")
    @GetMapping("/equipes")
    List<EquipeNaFonteResposta> equipes(
            @Parameter(description = "Trecho do nome") @RequestParam @NotBlank @Size(max = 60) String nome) {
        return servico.buscarEquipes(nome).stream()
                .map(EquipeNaFonteResposta::de)
                .toList();
    }

    @Operation(
            operationId = "listarCampeonatosNaFonte",
            summary = "Campeonatos da equipe na temporada, com o que dá para importar (GESTOR e ANALISTA)")
    @GetMapping("/campeonatos")
    List<CampeonatoNaFonteResposta> campeonatos(
            @RequestParam @Pattern(regexp = "\\d{1,9}") String equipeId,
            @RequestParam @Min(1900) @Max(2100) int temporada) {
        return servico.campeonatos(equipeId, temporada).stream()
                .map(CampeonatoNaFonteResposta::de)
                .toList();
    }

    @Operation(
            operationId = "vincularClubeAFonte",
            summary = "Cria competições e fontes dos campeonatos escolhidos e dispara a primeira coleta (GESTOR)")
    @PostMapping
    List<CampeonatoVinculadoResposta> vincular(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VinculoComAFonteRequisicao requisicao) {
        return servico
                .vincular(
                        UUID.fromString(jwt.getSubject()),
                        requisicao.equipeId(),
                        requisicao.equipe(),
                        requisicao.temporada(),
                        requisicao.campeonatos())
                .stream()
                .map(CampeonatoVinculadoResposta::de)
                .toList();
    }

    @Operation(
            operationId = "listarElencoDaFonte",
            summary = "Elenco atual da equipe vinculada, com a data de nascimento da temporada quando a fonte"
                    + " tem, e o que já está no elenco (GESTOR e ANALISTA)")
    @GetMapping("/elenco")
    ElencoDaFonteResposta elenco(@RequestParam @Min(1900) @Max(2100) int temporada) {
        return ElencoDaFonteResposta.de(elenco.listar(temporada));
    }

    @Operation(
            operationId = "adicionarAtletaDaFonte",
            summary = "Cria o atleta com a posição e a data confirmadas e o liga ao id da fonte (GESTOR)")
    @PostMapping("/elenco/{atletaNaFonteId}/adicionar")
    AtletaDaFonteResposta adicionar(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @Pattern(regexp = "\\d{1,9}") String atletaNaFonteId,
            @Valid @RequestBody AtletaDaFonteRequisicao requisicao) {
        return AtletaDaFonteResposta.de(elenco.adicionar(
                UUID.fromString(jwt.getSubject()),
                atletaNaFonteId,
                requisicao.temporada(),
                requisicao.posicao(),
                requisicao.dataNascimento()));
    }

    @Operation(
            operationId = "ligarAtletaDaFonte",
            summary = "Liga o atleta da fonte a um atleta que já estava no elenco, sem duplicar (GESTOR)")
    @PostMapping("/elenco/{atletaNaFonteId}/ligar")
    AtletaDaFonteResposta ligar(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @Pattern(regexp = "\\d{1,9}") String atletaNaFonteId,
            @Valid @RequestBody LigacaoDeAtletaDaFonteRequisicao requisicao) {
        return AtletaDaFonteResposta.de(elenco.ligar(
                UUID.fromString(jwt.getSubject()), atletaNaFonteId, requisicao.temporada(), requisicao.atletaId()));
    }
}
