package br.com.gestaofutebol.calendario.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import br.com.gestaofutebol.calendario.dominio.ConferenciaDaTabela;
import br.com.gestaofutebol.calendario.dominio.DivergenciaDeTabela;
import br.com.gestaofutebol.calendario.dominio.DivergenciasDeTabela;
import br.com.gestaofutebol.calendario.dominio.TabelaDivergente;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confere a tabela calculada com a classificação oficial trazida por uma fonte (T015). Divergência nova
 * fica aberta e publica {@link TabelaDivergente} (alerta para o analista); a mesma divergência numa
 * coleta seguinte não repete; uma diferente substitui a anterior; tabelas iguais encerram a aberta.
 */
@Service
public class ConferenciaDaTabelaServico {

    /** Resultado de uma conferência. */
    public enum Resultado {
        IGUAIS,
        DIVERGENCIA_NOVA,
        DIVERGENCIA_JA_ABERTA,
        NAO_SE_APLICA
    }

    /** Uma linha da classificação oficial, já com o time do sistema. */
    public record LinhaOficial(UUID timeId, int posicao, int pontos, int jogos) {}

    private final ClassificacaoServico classificacao;
    private final Competicoes competicoes;
    private final Times times;
    private final DivergenciasDeTabela divergencias;
    private final ContextoDeClube contexto;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;

    public ConferenciaDaTabelaServico(
            ClassificacaoServico classificacao,
            Competicoes competicoes,
            Times times,
            DivergenciasDeTabela divergencias,
            ContextoDeClube contexto,
            PublicadorDeEventos eventos,
            Clock relogio) {
        this.classificacao = classificacao;
        this.competicoes = competicoes;
        this.times = times;
        this.divergencias = divergencias;
        this.contexto = contexto;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /**
     * Compara e registra. Chamado pela importação, na transação da coleta.
     *
     * @return {@code NAO_SE_APLICA} para competição de mata-mata (não tem tabela)
     */
    @Transactional
    public Resultado conferir(
            UUID competicaoId, UUID fonteId, String fonte, UUID coletaId, List<LinhaOficial> oficial) {
        UUID clubeId = contexto.clubeAtual();
        Optional<Competicao> competicao = competicoes.porId(clubeId, competicaoId);
        if (competicao.isEmpty() || competicao.get().tipo() != TipoCompeticao.PONTOS_CORRIDOS || oficial.isEmpty()) {
            return Resultado.NAO_SE_APLICA;
        }
        List<ConferenciaDaTabela.Linha> calculada =
                classificacao.tabela(competicaoId, Mando.GERAL, Optional.empty()).linhas().stream()
                        .map(l -> new ConferenciaDaTabela.Linha(
                                l.linha().timeId(),
                                l.linha().posicao(),
                                l.linha().pontos(),
                                l.linha().jogos()))
                        .toList();
        List<ConferenciaDaTabela.Linha> daFonte = oficial.stream()
                .map(l -> new ConferenciaDaTabela.Linha(l.timeId(), l.posicao(), l.pontos(), l.jogos()))
                .toList();
        Set<UUID> envolvidos = new HashSet<>();
        calculada.forEach(l -> envolvidos.add(l.timeId()));
        daFonte.forEach(l -> envolvidos.add(l.timeId()));
        Map<UUID, String> nomes = times.porIds(envolvidos).stream().collect(Collectors.toMap(Time::id, Time::nome));
        List<ConferenciaDaTabela.Diferenca> diferencas = ConferenciaDaTabela.comparar(calculada, daFonte, nomes::get);

        Instant agora = Instant.now(relogio);
        Optional<DivergenciaDeTabela> aberta = divergencias.aberta(clubeId, competicaoId, fonteId);
        if (diferencas.isEmpty()) {
            aberta.ifPresent(a -> divergencias.superar(clubeId, a.id(), agora));
            return Resultado.IGUAIS;
        }
        String chave = ConferenciaDaTabela.chave(diferencas);
        if (aberta.filter(a -> a.chave().equals(chave)).isPresent()) {
            return Resultado.DIVERGENCIA_JA_ABERTA;
        }
        aberta.ifPresent(a -> divergencias.superar(clubeId, a.id(), agora));
        divergencias.salvar(new DivergenciaDeTabela(
                UUID.randomUUID(),
                clubeId,
                competicaoId,
                fonteId,
                fonte,
                coletaId,
                chave,
                diferencas,
                DivergenciaDeTabela.Situacao.ABERTA,
                agora,
                null));
        eventos.publicar(new TabelaDivergente(
                UUID.randomUUID(),
                clubeId,
                competicaoId,
                competicao.get().nome() + " " + competicao.get().temporada(),
                fonte,
                chave,
                diferencas.stream()
                        .map(ConferenciaDaTabela.Diferenca::descrever)
                        .toList(),
                agora));
        return Resultado.DIVERGENCIA_NOVA;
    }

    /** Divergência aberta com o nome da competição. */
    public record DivergenciaComCompeticao(DivergenciaDeTabela divergencia, String competicao) {}

    /** Divergências abertas do clube, da mais recente (painel do analista). */
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ANALISTA', 'GESTOR')")
    public Pagina<DivergenciaComCompeticao> abertas(PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        Pagina<DivergenciaDeTabela> pagina = divergencias.abertas(clubeId, pedido);
        Map<UUID, String> nomes = pagina.itens().stream()
                .map(DivergenciaDeTabela::competicaoId)
                .distinct()
                .collect(Collectors.toMap(
                        Function.identity(),
                        id -> competicoes
                                .porId(clubeId, id)
                                .map(c -> c.nome() + " " + c.temporada())
                                .orElse("Competição")));
        return pagina.map(d -> new DivergenciaComCompeticao(d, nomes.get(d.competicaoId())));
    }
}
