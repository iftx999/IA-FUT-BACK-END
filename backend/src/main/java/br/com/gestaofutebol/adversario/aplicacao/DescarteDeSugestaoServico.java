package br.com.gestaofutebol.adversario.aplicacao;

import br.com.gestaofutebol.adversario.dominio.MotivoDoDescarte;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.Afirmacao;
import br.com.gestaofutebol.adversario.dominio.RelatorioGerado;
import br.com.gestaofutebol.adversario.dominio.RelatoriosDoAdversario;
import br.com.gestaofutebol.adversario.dominio.SugestaoDescartada;
import br.com.gestaofutebol.adversario.dominio.SugestoesDescartadas;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A comissão descarta sugestões do cruzamento (T030): elas são apoio, não ordem. O descarte fica registrado
 * e vale nas outras versões do relatório da partida enquanto os dados que sustentam a sugestão não mudarem.
 */
@Service
public class DescarteDeSugestaoServico {

    private static final String LEITURA = "@permissaoDoRelatorio.podeLer(authentication)";
    private static final String DECIDEM = "hasAnyRole('GESTOR', 'COMISSAO_TECNICA')";

    private final RelatoriosDoAdversario relatorios;
    private final SugestoesDescartadas descartadas;
    private final ConsultaUsuarios usuarios;
    private final ContextoDeClube contexto;
    private final Clock relogio;

    DescarteDeSugestaoServico(
            RelatoriosDoAdversario relatorios,
            SugestoesDescartadas descartadas,
            ConsultaUsuarios usuarios,
            ContextoDeClube contexto,
            Clock relogio) {
        this.relatorios = relatorios;
        this.descartadas = descartadas;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.relogio = relogio;
    }

    /** @param afirmacao posição da sugestão na seção do cruzamento desta versão, a partir de 0 */
    public record Descarte(int afirmacao, MotivoDoDescarte motivo, String por, Instant em) {}

    /** Sugestões desta versão que estão descartadas, na ordem do relatório. */
    @Transactional(readOnly = true)
    @PreAuthorize(LEITURA)
    public List<Descarte> doRelatorio(UUID relatorioId) {
        return listar(relatorio(relatorioId));
    }

    /** @throws IllegalArgumentException se a versão não tem essa sugestão no cruzamento */
    @Transactional
    @PreAuthorize(DECIDEM)
    public List<Descarte> descartar(UUID relatorioId, int afirmacao, MotivoDoDescarte motivo, UUID usuario) {
        RelatorioGerado g = relatorio(relatorioId);
        RelatorioDoAdversario r = g.relatorio();
        descartadas.descartar(
                contexto.clubeAtual(),
                new SugestaoDescartada(
                        UUID.randomUUID(),
                        r.partidaId(),
                        g.id(),
                        afirmacao,
                        SugestaoDescartada.chaveDe(r, sugestao(r, afirmacao)),
                        motivo,
                        usuario,
                        agora()));
        return listar(g);
    }

    /** Desfaz o descarte. O registro de que houve um descarte continua guardado. */
    @Transactional
    @PreAuthorize(DECIDEM)
    public List<Descarte> restaurar(UUID relatorioId, int afirmacao, UUID usuario) {
        RelatorioGerado g = relatorio(relatorioId);
        RelatorioDoAdversario r = g.relatorio();
        descartadas.restaurar(
                contexto.clubeAtual(),
                r.partidaId(),
                SugestaoDescartada.chaveDe(r, sugestao(r, afirmacao)),
                usuario,
                agora());
        return listar(g);
    }

    private List<Descarte> listar(RelatorioGerado g) {
        Map<String, SugestaoDescartada> porChave =
                descartadas.daPartida(contexto.clubeAtual(), g.relatorio().partidaId()).stream()
                        .collect(Collectors.toMap(SugestaoDescartada::chave, Function.identity()));
        if (porChave.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> nomes = usuarios.nomes(porChave.values().stream()
                .map(SugestaoDescartada::descartadaPor)
                .collect(Collectors.toSet()));
        List<Descarte> lista = new ArrayList<>();
        List<Afirmacao> sugestoes = SugestaoDescartada.sugestoesDe(g.relatorio());
        for (int i = 0; i < sugestoes.size(); i++) {
            SugestaoDescartada d = porChave.get(SugestaoDescartada.chaveDe(g.relatorio(), sugestoes.get(i)));
            if (d != null) {
                lista.add(new Descarte(i, d.motivo(), nomes.getOrDefault(d.descartadaPor(), "—"), d.descartadaEm()));
            }
        }
        return lista;
    }

    private RelatorioGerado relatorio(UUID id) {
        return relatorios
                .porId(contexto.clubeAtual(), id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("relatório"));
    }

    private static Afirmacao sugestao(RelatorioDoAdversario r, int posicao) {
        List<Afirmacao> sugestoes = SugestaoDescartada.sugestoesDe(r);
        if (posicao < 0 || posicao >= sugestoes.size()) {
            throw new IllegalArgumentException("o relatório não tem essa sugestão no cruzamento");
        }
        return sugestoes.get(posicao);
    }

    private Instant agora() {
        return Instant.now(relogio).truncatedTo(ChronoUnit.MICROS);
    }
}
