package br.com.gestaofutebol.clube.aplicacao;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.clube.dominio.CorHex;
import br.com.gestaofutebol.clube.dominio.Escudo;
import br.com.gestaofutebol.clube.dominio.Escudos;
import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;

/** Consulta e edição dos dados básicos do clube do usuário logado. */
@Service
public class ClubeServico {

    private final Clubes clubes;
    private final Times times;
    private final Escudos escudos;
    private final ContextoDeClube contexto;
    private final Clock relogio;
    private final long tamanhoMaximoDoEscudo;

    public ClubeServico(
            Clubes clubes,
            Times times,
            Escudos escudos,
            ContextoDeClube contexto,
            Clock relogio,
            @Value("${gf.clube.escudo.tamanho-maximo}") DataSize tamanhoMaximoDoEscudo) {
        this.clubes = clubes;
        this.times = times;
        this.escudos = escudos;
        this.contexto = contexto;
        this.relogio = relogio;
        this.tamanhoMaximoDoEscudo = tamanhoMaximoDoEscudo.toBytes();
    }

    /** Clube com o time e, se houver escudo, quando ele foi trocado (para o navegador renovar o cache). */
    public record ClubeComTime(Clube clube, Time time, Optional<Instant> escudoAtualizadoEm) {}

    @Transactional(readOnly = true)
    public ClubeComTime atual() {
        return detalhar(carregar());
    }

    @Transactional
    @PreAuthorize("hasRole('GESTOR')")
    public ClubeComTime atualizar(String nome, Serie serie) {
        return detalhar(clubes.salvar(carregar().comDadosBasicos(nome, serie)));
    }

    @Transactional
    @PreAuthorize("hasRole('GESTOR')")
    public ClubeComTime atualizarCores(CorHex primaria, CorHex secundaria) {
        return detalhar(clubes.salvar(carregar().comCores(primaria, secundaria)));
    }

    @Transactional(readOnly = true)
    public Optional<Escudo> escudo() {
        return escudos.doClube(contexto.clubeAtual());
    }

    @Transactional
    @PreAuthorize("hasRole('GESTOR')")
    public ClubeComTime enviarEscudo(byte[] conteudo) {
        Clube clube = carregar();
        escudos.salvar(Escudo.enviado(clube.id(), conteudo, tamanhoMaximoDoEscudo, Instant.now(relogio)));
        return detalhar(clube);
    }

    @Transactional
    @PreAuthorize("hasRole('GESTOR')")
    public ClubeComTime removerEscudo() {
        Clube clube = carregar();
        escudos.remover(clube.id());
        return detalhar(clube);
    }

    public long tamanhoMaximoDoEscudo() {
        return tamanhoMaximoDoEscudo;
    }

    private ClubeComTime detalhar(Clube clube) {
        Time time = times.porId(clube.timeId()).orElseThrow(() -> new RecursoNaoEncontradoException("Time"));
        return new ClubeComTime(clube, time, escudos.atualizadoEm(clube.id()));
    }

    private Clube carregar() {
        return clubes.porId(contexto.clubeAtual()).orElseThrow(() -> new RecursoNaoEncontradoException("Clube"));
    }
}
