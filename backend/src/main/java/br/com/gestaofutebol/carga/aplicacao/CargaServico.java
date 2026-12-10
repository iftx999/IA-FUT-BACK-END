package br.com.gestaofutebol.carga.aplicacao;

import br.com.gestaofutebol.carga.dominio.AtletaDoElenco;
import br.com.gestaofutebol.carga.dominio.CargaAlterada;
import br.com.gestaofutebol.carga.dominio.CargaTreino;
import br.com.gestaofutebol.carga.dominio.CargasDeTreino;
import br.com.gestaofutebol.carga.dominio.ElencoParaCarga;
import br.com.gestaofutebol.carga.dominio.ImportacaoDeCarga;
import br.com.gestaofutebol.carga.dominio.OrigemDaCarga;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lançamento (por atleta, em grupo ou por planilha) e remoção de carga de treino. */
@Service
@PreAuthorize("hasAnyRole('GESTOR', 'PREPARACAO_FISICA')")
public class CargaServico {

    public record Lancamento(UUID atletaId, int minutos, BigDecimal carga, Integer pse) {}

    public record ResultadoDaImportacao(int importadas, List<ImportacaoDeCarga.ErroDeLinha> erros) {}

    private final CargasDeTreino cargas;
    private final ElencoParaCarga elenco;
    private final ContextoDeClube contexto;
    private final Calendario calendario;
    private final PublicadorDeEventos eventos;

    public CargaServico(
            CargasDeTreino cargas,
            ElencoParaCarga elenco,
            ContextoDeClube contexto,
            Calendario calendario,
            PublicadorDeEventos eventos) {
        this.cargas = cargas;
        this.elenco = elenco;
        this.contexto = contexto;
        this.calendario = calendario;
        this.eventos = eventos;
    }

    /** Mesma data e sessão para todos (grupo); um lançamento só é o caso individual. */
    @Transactional
    public List<CargaTreino> lancar(LocalDate data, int sessao, List<Lancamento> lancamentos) {
        UUID clubeId = contexto.clubeAtual();
        CargaTreino.validarData(data, calendario.hoje());
        if (lancamentos.isEmpty()) {
            throw new IllegalArgumentException("escolha ao menos um atleta");
        }
        Set<UUID> ativos =
                elenco.ativos(clubeId).stream().map(AtletaDoElenco::id).collect(Collectors.toSet());
        Set<UUID> vistos = new java.util.HashSet<>();
        for (Lancamento l : lancamentos) {
            if (!ativos.contains(l.atletaId())) {
                throw new IllegalArgumentException("atleta fora do elenco ativo: " + l.atletaId());
            }
            if (!vistos.add(l.atletaId())) {
                throw new IllegalArgumentException("atleta repetido no lançamento");
            }
        }
        List<CargaTreino> salvas = lancamentos.stream()
                .map(l -> cargas.salvar(new CargaTreino(
                        UUID.randomUUID(),
                        clubeId,
                        l.atletaId(),
                        data,
                        sessao,
                        l.minutos(),
                        l.carga(),
                        l.pse(),
                        OrigemDaCarga.MANUAL)))
                .toList();
        eventos.publicar(new CargaAlterada(clubeId));
        return salvas;
    }

    /** Grava as linhas válidas da planilha e devolve os erros das outras, por linha. */
    @Transactional
    public ResultadoDaImportacao importar(String csv) {
        UUID clubeId = contexto.clubeAtual();
        Map<String, List<UUID>> porNome = elenco.ativos(clubeId).stream()
                .collect(Collectors.groupingBy(
                        AtletaDoElenco::nomeBusca, Collectors.mapping(AtletaDoElenco::id, Collectors.toList())));
        var resultado = ImportacaoDeCarga.ler(
                csv,
                nome -> {
                    List<UUID> ids = porNome.getOrDefault(nome, List.of());
                    return switch (ids.size()) {
                        case 0 -> new ImportacaoDeCarga.Atleta.NaoEncontrado();
                        case 1 -> new ImportacaoDeCarga.Atleta.Encontrado(ids.getFirst());
                        default -> new ImportacaoDeCarga.Atleta.Ambiguo();
                    };
                },
                calendario.hoje());
        cargas.salvarTodas(resultado.validas().stream()
                .map(l -> new CargaTreino(
                        UUID.randomUUID(),
                        clubeId,
                        l.atletaId(),
                        l.data(),
                        l.sessao(),
                        l.minutos(),
                        l.carga(),
                        l.pse(),
                        OrigemDaCarga.CSV))
                .toList());
        if (!resultado.validas().isEmpty()) {
            eventos.publicar(new CargaAlterada(clubeId));
        }
        return new ResultadoDaImportacao(resultado.validas().size(), resultado.erros());
    }

    @Transactional
    public void remover(UUID id) {
        UUID clubeId = contexto.clubeAtual();
        cargas.porId(clubeId, id).orElseThrow(() -> new RecursoNaoEncontradoException("Carga"));
        cargas.remover(clubeId, id);
        eventos.publicar(new CargaAlterada(clubeId));
    }
}
