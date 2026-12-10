package br.com.gestaofutebol.elenco.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.elenco.dominio.Contrato;
import br.com.gestaofutebol.elenco.dominio.Contratos;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Contrato do atleta. Restrito ao GESTOR também aqui, além do controller. */
@Service
@PreAuthorize("hasRole('GESTOR')")
public class ContratoServico {

    private final Atletas atletas;
    private final Contratos contratos;
    private final ContextoDeClube contexto;

    public ContratoServico(Atletas atletas, Contratos contratos, ContextoDeClube contexto) {
        this.atletas = atletas;
        this.contratos = contratos;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public Contrato doAtleta(UUID atletaId) {
        UUID clube = contexto.clubeAtual();
        atleta(clube, atletaId);
        return contratos.doAtleta(clube, atletaId).orElseThrow(() -> new RecursoNaoEncontradoException("Contrato"));
    }

    @Transactional
    public Contrato definir(UUID atletaId, LocalDate inicio, LocalDate fim) {
        UUID clube = contexto.clubeAtual();
        Atleta atleta = atleta(clube, atletaId);
        Contrato contrato = contratos
                .doAtleta(clube, atletaId)
                .map(existente -> existente.comPeriodo(inicio, fim))
                .orElseGet(() -> Contrato.novo(atleta, inicio, fim));
        return contratos.salvar(contrato);
    }

    private Atleta atleta(UUID clube, UUID atletaId) {
        return atletas.porId(clube, atletaId).orElseThrow(() -> new RecursoNaoEncontradoException("Atleta"));
    }
}
