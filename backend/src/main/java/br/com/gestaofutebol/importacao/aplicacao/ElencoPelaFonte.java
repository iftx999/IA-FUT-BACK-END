package br.com.gestaofutebol.importacao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.elenco.aplicacao.ElencoServico;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.elenco.dominio.FiltroDeAtletas;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.importacao.aplicacao.ClubePelaFonte.Vinculo;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.AtletaNaFonte;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.Nascimentos;
import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import br.com.gestaofutebol.importacao.dominio.Equivalencias;
import br.com.gestaofutebol.importacao.dominio.SugestaoDeElenco;
import br.com.gestaofutebol.importacao.dominio.SugestaoDeElenco.Linha;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import br.com.gestaofutebol.ingestao.aplicacao.FonteDadosServico;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Elenco sugerido pela fonte (T036): com a equipe vinculada (T035), o gestor vê o elenco da fonte e
 * adiciona cada atleta com a posição e a data que ele confirma. Adicionar (ou ligar a um atleta que já
 * estava no elenco) liga o id da fonte ao atleta em todas as fontes do catálogo do clube, e os cartões
 * importados depois entram sem passar pela revisão de nomes. Nada é cadastrado sem o gestor.
 */
@Service
public class ElencoPelaFonte {

    /** O elenco da fonte, linha a linha. {@code aviso}: por que faltam datas de nascimento. */
    public record ElencoSugerido(String equipeId, String equipe, int temporada, List<Linha> atletas, String aviso) {}

    private final ClubePelaFonte clubePelaFonte;
    private final CatalogoDaFonte catalogo;
    private final FonteDadosServico fontes;
    private final Equivalencias equivalencias;
    private final Atletas atletas;
    private final ElencoServico elenco;
    private final LigacoesDoGestor ligacoes;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;

    ElencoPelaFonte(
            ClubePelaFonte clubePelaFonte,
            CatalogoDaFonte catalogo,
            FonteDadosServico fontes,
            Equivalencias equivalencias,
            Atletas atletas,
            ElencoServico elenco,
            LigacoesDoGestor ligacoes,
            ContextoDeClube contexto,
            TransactionTemplate transacao) {
        this.clubePelaFonte = clubePelaFonte;
        this.catalogo = catalogo;
        this.fontes = fontes;
        this.equivalencias = equivalencias;
        this.atletas = atletas;
        this.elenco = elenco;
        this.ligacoes = ligacoes;
        this.contexto = contexto;
        this.transacao = transacao;
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA')")
    public ElencoSugerido listar(int temporada) {
        Vinculo vinculo = vinculo();
        List<AtletaNaFonte> daFonte = catalogo.elenco(vinculo.equipeId());
        Nascimentos nascimentos = catalogo.nascimentos(vinculo.equipeId(), temporada);
        UUID clubeId = contexto.clubeAtual();
        List<Linha> linhas = transacao.execute(
                s -> SugestaoDeElenco.montar(daFonte, nascimentos.porAtleta(), ligados(clubeId), doClube(clubeId)));
        return new ElencoSugerido(vinculo.equipeId(), vinculo.equipe(), temporada, linhas, nascimentos.aviso());
    }

    /** Cria o atleta com a posição e a data confirmadas pelo gestor e o liga ao id da fonte. */
    @PreAuthorize("hasRole('GESTOR')")
    public Linha adicionar(
            UUID usuarioId, String atletaNaFonteId, int temporada, Posicao posicao, LocalDate dataNascimento) {
        return incluir(
                usuarioId,
                atletaNaFonteId,
                temporada,
                (clubeId, naFonte) -> elenco.cadastrar(naFonte.nome(), posicao, dataNascimento)
                        .atleta()
                        .id());
    }

    /** Liga o id da fonte a um atleta que já estava no elenco (cadastrado à mão), sem duplicar. */
    @PreAuthorize("hasRole('GESTOR')")
    public Linha ligar(UUID usuarioId, String atletaNaFonteId, int temporada, UUID atletaId) {
        return incluir(usuarioId, atletaNaFonteId, temporada, (clubeId, naFonte) -> {
            Atleta atleta = atletas.porId(clubeId, atletaId)
                    .filter(Atleta::ativo)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Atleta ativo do elenco"));
            if (ligados(clubeId).containsValue(atleta.id())) {
                throw new ConflitoException(atleta.nome() + " já está ligado a outro atleta da fonte.");
            }
            return atleta.id();
        });
    }

    private Linha incluir(
            UUID usuarioId,
            String atletaNaFonteId,
            int temporada,
            BiFunction<UUID, AtletaNaFonte, UUID> atletaDoClube) {
        Vinculo vinculo = vinculo();
        AtletaNaFonte naFonte = catalogo.elenco(vinculo.equipeId()).stream()
                .filter(a -> a.id().equals(atletaNaFonteId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atleta no elenco da equipe na fonte"));
        Nascimentos nascimentos = catalogo.nascimentos(vinculo.equipeId(), temporada);
        UUID clubeId = contexto.clubeAtual();
        return transacao.execute(s -> {
            if (ligados(clubeId).containsKey(naFonte.id())) {
                throw new ConflitoException(naFonte.nome() + " já está no elenco.");
            }
            UUID atleta = atletaDoClube.apply(clubeId, naFonte);
            for (FonteDados fonte : fontesDoCatalogo(clubeId)) {
                ligacoes.ligar(
                        clubeId, fonte.id(), TipoDeEntidade.ATLETA, naFonte.id(), naFonte.nome(), atleta, usuarioId);
            }
            return SugestaoDeElenco.montar(
                            List.of(naFonte), nascimentos.porAtleta(), ligados(clubeId), doClube(clubeId))
                    .getFirst();
        });
    }

    private Vinculo vinculo() {
        return clubePelaFonte
                .vinculo()
                .orElseThrow(() -> new ConflitoException(
                        "O clube ainda não está vinculado a uma equipe da fonte: use \"Montar pela fonte\" antes."));
    }

    /** Id do atleta na fonte → atleta do clube, juntando as fontes do catálogo. */
    private Map<String, UUID> ligados(UUID clubeId) {
        Map<String, UUID> ligados = new HashMap<>();
        for (FonteDados fonte : fontesDoCatalogo(clubeId)) {
            for (Equivalencia e : equivalencias.ligadas(clubeId, fonte.id(), TipoDeEntidade.ATLETA)) {
                if (e.entidadeId() != null) {
                    ligados.putIfAbsent(e.idExterno(), e.entidadeId());
                }
            }
        }
        return ligados;
    }

    private List<Atleta> doClube(UUID clubeId) {
        List<Atleta> todos = new ArrayList<>(atletas.buscar(
                clubeId, new FiltroDeAtletas(Optional.empty(), Optional.empty(), Optional.empty(), true)));
        todos.addAll(atletas.buscar(
                clubeId, new FiltroDeAtletas(Optional.empty(), Optional.empty(), Optional.empty(), false)));
        return todos;
    }

    private List<FonteDados> fontesDoCatalogo(UUID clubeId) {
        return fontes.listar().stream()
                .filter(f -> f.clubeId().equals(clubeId) && catalogo.conector().equals(f.conector()))
                .toList();
    }
}
