package br.com.gestaofutebol.tatica.aplicacao;

import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.tatica.dominio.Desenho;
import br.com.gestaofutebol.tatica.dominio.Escalacao;
import br.com.gestaofutebol.tatica.dominio.Escalacoes;
import br.com.gestaofutebol.tatica.dominio.Formacao;
import br.com.gestaofutebol.tatica.dominio.Formacoes;
import br.com.gestaofutebol.tatica.dominio.Limites;
import br.com.gestaofutebol.tatica.dominio.Versao;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Escalação por partida (T009). Leitura para todos os perfis; gravação para GESTOR e
 * COMISSAO_TECNICA. Atleta suspenso, lesionado ou pendurado pode ser escalado: o aviso é da tela,
 * a decisão é da comissão. A partida aceita as versões A e B (T034); a primeira salva é a do jogo até
 * alguém trocar.
 */
@Service
public class EscalacaoServico {

    private final Formacoes formacoes;
    private final Escalacoes escalacoes;
    private final Partidas partidas;
    private final Clubes clubes;
    private final Atletas atletas;
    private final ContextoDeClube contexto;
    private final Clock relogio;
    private final Limites limites;

    public EscalacaoServico(
            Formacoes formacoes,
            Escalacoes escalacoes,
            Partidas partidas,
            Clubes clubes,
            Atletas atletas,
            ContextoDeClube contexto,
            Clock relogio,
            @Value("${gf.tatica.maximo-reservas}") int maximoReservas,
            @Value("${gf.tatica.maximo-setas}") int maximoSetas) {
        this.formacoes = formacoes;
        this.escalacoes = escalacoes;
        this.partidas = partidas;
        this.clubes = clubes;
        this.atletas = atletas;
        this.contexto = contexto;
        this.relogio = relogio;
        this.limites = new Limites(maximoReservas, maximoSetas);
    }

    public List<Formacao> formacoes() {
        return formacoes.todas();
    }

    public Limites limites() {
        return limites;
    }

    @Transactional(readOnly = true)
    public EscalacoesDaPartida daPartida(UUID partidaId) {
        UUID clubeId = contexto.clubeAtual();
        partida(clubeId, partidaId);
        return new EscalacoesDaPartida(
                escalacoes.versoes(clubeId, partidaId).stream()
                        .map(e -> detalhar(clubeId, e))
                        .toList(),
                escalacoes.anteriorA(clubeId, partidaId).map(e -> detalhar(clubeId, e)));
    }

    /** Grava (ou substitui) uma versão da escalação da partida do time do clube. Só atletas ativos do clube. */
    @Transactional
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    public EscalacaoDetalhada salvar(
            UUID partidaId,
            Versao versao,
            String codigoFormacao,
            List<UUID> titulares,
            List<UUID> reservas,
            Desenho desenho) {
        UUID clubeId = contexto.clubeAtual();
        Partida partida = partida(clubeId, partidaId);
        UUID timeDoClube = clubes.porId(clubeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Clube não encontrado."))
                .timeId();
        if (!partida.envolve(timeDoClube)) {
            throw new IllegalArgumentException("a partida não é do time do clube");
        }
        Formacao formacao = formacoes
                .porCodigo(codigoFormacao)
                .orElseThrow(() -> new IllegalArgumentException("formação desconhecida: " + codigoFormacao));
        List<Escalacao> salvas = escalacoes.versoes(clubeId, partidaId);
        Optional<Escalacao> existente =
                salvas.stream().filter(e -> e.versao() == versao).findFirst();
        Escalacao nova = Escalacao.montar(
                existente.map(Escalacao::id).orElse(null),
                clubeId,
                partidaId,
                versao,
                existente.map(Escalacao::principal).orElse(salvas.isEmpty()),
                formacao,
                titulares,
                reservas,
                desenho,
                limites,
                Instant.now(relogio));
        Map<UUID, Atleta> encontrados = indexar(atletas.porIds(clubeId, nova.atletas()));
        boolean todosAtivos = nova.atletas().stream()
                .allMatch(
                        id -> encontrados.containsKey(id) && encontrados.get(id).ativo());
        if (!todosAtivos) {
            throw new IllegalArgumentException("só atletas ativos do elenco podem ser escalados");
        }
        return detalhar(escalacoes.salvar(nova), encontrados);
    }

    /** Escolhe a versão usada no jogo: só ela conta nos minutos jogados e no relatório do adversário. */
    @Transactional
    @PreAuthorize("hasAnyRole('GESTOR', 'COMISSAO_TECNICA')")
    public void usarNoJogo(UUID partidaId, Versao versao) {
        UUID clubeId = contexto.clubeAtual();
        partida(clubeId, partidaId);
        if (escalacoes.versoes(clubeId, partidaId).stream().noneMatch(e -> e.versao() == versao)) {
            throw new RecursoNaoEncontradoException("Versão não encontrada: salve a escalação antes.");
        }
        escalacoes.definirPrincipal(clubeId, partidaId, versao);
    }

    private EscalacaoDetalhada detalhar(UUID clubeId, Escalacao e) {
        return detalhar(e, indexar(atletas.porIds(clubeId, e.atletas())));
    }

    private static EscalacaoDetalhada detalhar(Escalacao e, Map<UUID, Atleta> porId) {
        return new EscalacaoDetalhada(
                e,
                e.titulares().stream().map(porId::get).toList(),
                e.reservas().stream().map(porId::get).toList());
    }

    private static Map<UUID, Atleta> indexar(List<Atleta> lista) {
        return lista.stream().collect(Collectors.toMap(Atleta::id, Function.identity()));
    }

    private Partida partida(UUID clubeId, UUID partidaId) {
        return partidas.porId(clubeId, partidaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Partida não encontrada."));
    }
}
