package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta para outros módulos (alertas): a fonte está falhando desde quando? Roda no contexto do clube. */
@Service
public class SituacaoDasFontes {

    /**
     * Falhas seguidas da fonte desde a última coleta que deu certo.
     *
     * @param primeiraFalha id da coleta que abriu a sequência: identifica o "episódio" de falha
     */
    public record FalhaEmCurso(String fonte, UUID primeiraFalha, int falhas, String ultimoErro) {}

    private final ColetasBrutas coletas;
    private final FontesDeDados fontes;

    public SituacaoDasFontes(ColetasBrutas coletas, FontesDeDados fontes) {
        this.coletas = coletas;
        this.fontes = fontes;
    }

    @Transactional(readOnly = true)
    public Optional<FalhaEmCurso> falhaEmCurso(UUID clubeId, UUID fonteId) {
        List<ColetaBruta> falhas = coletas.falhasSeguidas(clubeId, fonteId);
        if (falhas.isEmpty()) {
            return Optional.empty();
        }
        String nome = fontes.porId(clubeId, fonteId).map(FonteDados::nome).orElse("Fonte");
        return Optional.of(new FalhaEmCurso(
                nome, falhas.getFirst().id(), falhas.size(), falhas.getLast().erro()));
    }
}
