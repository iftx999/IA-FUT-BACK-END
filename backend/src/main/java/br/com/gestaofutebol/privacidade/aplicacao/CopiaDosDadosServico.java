package br.com.gestaofutebol.privacidade.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.DadosDoAtleta;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Cópia de tudo o que o clube guarda sobre um atleta, menos a parte clínica (T040). Só GESTOR. */
@Service
@PreAuthorize("hasRole('GESTOR')")
public class CopiaDosDadosServico {

    /** O que fala do atleta e não vem na cópia. O leitor precisa saber que existe e a quem pedir. */
    static final List<String> FORA_DA_COPIA = List.of(
            "Lesões e tratamentos: são dados de saúde e saem pelo departamento médico.",
            "Relatórios e análises de adversário: podem citar o nome, a posição e a disponibilidade do atleta.",
            "Cópias de segurança: repetem estes mesmos dados até vencer o prazo de guarda.");

    public record Copia(Atleta atleta, Instant geradaEm, List<SecaoDeDados> secoes, List<String> foraDaCopia) {}

    private final List<DadosDoAtleta> modulos;
    private final Atletas atletas;
    private final ContextoDeClube contexto;
    private final Clock relogio;

    public CopiaDosDadosServico(List<DadosDoAtleta> modulos, Atletas atletas, ContextoDeClube contexto, Clock relogio) {
        this.modulos = List.copyOf(modulos);
        this.atletas = atletas;
        this.contexto = contexto;
        this.relogio = relogio;
    }

    /** Repeatable read: todas as seções retratam o mesmo instante. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Copia doAtleta(UUID atletaId) {
        UUID clubeId = contexto.clubeAtual();
        Atleta atleta = atletas.porId(clubeId, atletaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atleta não encontrado."));
        List<SecaoDeDados> secoes = modulos.stream()
                .flatMap(m -> m.doAtleta(clubeId, atletaId).stream())
                .toList();
        return new Copia(atleta, Instant.now(relogio), secoes, FORA_DA_COPIA);
    }
}
