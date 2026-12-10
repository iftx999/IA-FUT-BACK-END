package br.com.gestaofutebol.extracao.aplicacao;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.extracao.dominio.ConversaoDeFatos;
import br.com.gestaofutebol.extracao.dominio.ConversaoDeFatos.FatoCandidato;
import br.com.gestaofutebol.extracao.dominio.ConversaoDeFatos.Ligacao;
import br.com.gestaofutebol.extracao.dominio.TextoColetado;
import br.com.gestaofutebol.extracao.dominio.TextosColetados;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos.FatoExtraido;
import br.com.gestaofutebol.ia.dominio.IaIndisponivelException;
import br.com.gestaofutebol.ia.dominio.PedidoDeExtracao;
import br.com.gestaofutebol.ia.dominio.RespostaDaIaRejeitadaException;
import br.com.gestaofutebol.ia.dominio.ServicoDeIa;
import br.com.gestaofutebol.importacao.aplicacao.NomesCitados;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.verificacao.aplicacao.RegistroDeFatos;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Extrai os fatos dos textos pendentes (T022). A chamada à IA fica fora de transação (pode levar
 * dezenas de segundos); a leitura do lote e a gravação do resultado são transações curtas, no contexto
 * do clube.
 *
 * <p>Regras: fato sem trecho é descartado; fato de fonte não oficial é RUMOR, e o especulado é RUMOR
 * mesmo de fonte oficial; time é ligado pela reconciliação; atleta só é ligado ao elenco quando o fato
 * é do próprio clube (atleta de outro time não tem cadastro), e nome ambíguo vai para a revisão.
 */
@Service
public class ExtratorDeFatos {

    private static final Logger LOG = LoggerFactory.getLogger(ExtratorDeFatos.class);

    /** Quanto a rodada extraiu. */
    public record Resumo(int textos, int fatos, int adiados, int falhos) {
        static final Resumo VAZIO = new Resumo(0, 0, 0, 0);

        Resumo mais(Resumo outro) {
            return new Resumo(
                    textos + outro.textos, fatos + outro.fatos, adiados + outro.adiados, falhos + outro.falhos);
        }
    }

    private final TextosColetados textos;
    private final ServicoDeIa ia;
    private final FontesDeDados fontes;
    private final ColetasBrutas coletas;
    private final Clubes clubes;
    private final NomesCitados nomes;
    private final RegistroDeFatos registro;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;
    private final PropriedadesDaExtracao propriedades;
    private final Clock relogio;

    public ExtratorDeFatos(
            TextosColetados textos,
            ServicoDeIa ia,
            FontesDeDados fontes,
            ColetasBrutas coletas,
            Clubes clubes,
            NomesCitados nomes,
            RegistroDeFatos registro,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes,
            PropriedadesDaExtracao propriedades,
            Clock relogio) {
        this.textos = textos;
        this.ia = ia;
        this.fontes = fontes;
        this.coletas = coletas;
        this.clubes = clubes;
        this.nomes = nomes;
        this.registro = registro;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    /** Todos os clubes com texto pendente. Chamado pelo agendador. */
    public Resumo extrairPendentes() {
        Resumo total = Resumo.VAZIO;
        for (UUID clubeId : textos.clubesComPendentes()) {
            try {
                total = total.mais(extrairDoClube(clubeId));
            } catch (RuntimeException e) {
                LOG.error("Extração do clube {} falhou", clubeId, e);
            }
        }
        return total;
    }

    /** Um lote de textos pendentes do clube. */
    public Resumo extrairDoClube(UUID clubeId) {
        List<TextoColetado> lote = contexto.executarComo(
                clubeId, () -> transacao.execute(s -> textos.pendentes(clubeId, propriedades.lote())));
        Resumo resumo = Resumo.VAZIO;
        for (TextoColetado texto : lote == null ? List.<TextoColetado>of() : lote) {
            resumo = resumo.mais(extrair(texto));
        }
        return resumo;
    }

    private Resumo extrair(TextoColetado texto) {
        UUID clubeId = texto.clubeId();
        Optional<FonteDados> fonte =
                contexto.executarComo(clubeId, () -> transacao.execute(s -> fontes.porId(clubeId, texto.fonteId())));
        if (fonte == null || fonte.isEmpty()) {
            gravar(clubeId, () -> textos.falhar(clubeId, texto.id(), "fonte removida", agora()));
            return new Resumo(1, 0, 0, 1);
        }
        FatosExtraidos extraidos;
        try {
            extraidos = ia.extrairFatos(new PedidoDeExtracao(
                    texto.paraExtrair(),
                    new PedidoDeExtracao.FonteDoTexto(
                            fonte.get().nome(), fonte.get().tipo().name()),
                    null,
                    texto.publicadoEm()));
        } catch (IaIndisponivelException | IllegalStateException e) {
            // Fora do ar ou mal configurado (token): tenta de novo nas próximas rodadas, até o limite.
            if (texto.tentativas() + 1 >= propriedades.maxTentativas()) {
                gravar(
                        clubeId,
                        () -> textos.falhar(clubeId, texto.id(), "IA indisponível: " + e.getMessage(), agora()));
                return new Resumo(1, 0, 0, 1);
            }
            gravar(clubeId, () -> textos.adiar(clubeId, texto.id(), e.getMessage()));
            return new Resumo(0, 0, 1, 0);
        } catch (RespostaDaIaRejeitadaException | IllegalArgumentException e) {
            LOG.warn(
                    "Texto {} não pôde ser extraído: {}",
                    texto.id(),
                    e.getClass().getSimpleName());
            gravar(clubeId, () -> textos.falhar(clubeId, texto.id(), e.getMessage(), agora()));
            return new Resumo(1, 0, 0, 1);
        }
        Integer fatos =
                contexto.executarComo(clubeId, () -> transacao.execute(s -> registrar(texto, fonte.get(), extraidos)));
        return new Resumo(1, fatos == null ? 0 : fatos, 0, 0);
    }

    private int registrar(TextoColetado texto, FonteDados fonte, FatosExtraidos extraidos) {
        UUID clubeId = texto.clubeId();
        Instant agora = agora();
        ColetaBruta coleta = coletas.porId(clubeId, texto.coletaId())
                .orElseThrow(() -> new IllegalStateException("coleta do texto não encontrada: " + texto.coletaId()));
        UUID timeDoClube = clubes.porId(clubeId).map(Clube::timeId).orElse(null);
        List<RegistroDeFatos.FatoDoTexto> candidatos = new ArrayList<>();
        for (FatoExtraido extraido : extraidos.fatos()) {
            if (ConversaoDeFatos.tipo(extraido.tipo()).isEmpty()) {
                continue;
            }
            Ligacao ligacao = ligar(clubeId, fonte.id(), extraido, timeDoClube, agora);
            ConversaoDeFatos.converter(texto, extraido, ligacao, extraidos.modelo(), extraidos.versaoPrompt())
                    .map(ExtratorDeFatos::paraRegistro)
                    .ifPresent(candidatos::add);
        }
        List<UUID> ids = candidatos.isEmpty() ? List.of() : registro.registrarDoTexto(fonte, coleta, candidatos, agora);
        int distintos = (int) ids.stream().distinct().count();
        textos.concluir(clubeId, texto.id(), distintos, extraidos.modelo(), extraidos.versaoPrompt(), agora);
        return distintos;
    }

    private Ligacao ligar(UUID clubeId, UUID fonteId, FatoExtraido fato, UUID timeDoClube, Instant agora) {
        UUID time = fato.time() == null || fato.time().isBlank()
                ? null
                : nomes.time(clubeId, fonteId, fato.time(), agora).orElse(null);
        UUID atleta = null;
        if (time != null
                && time.equals(timeDoClube)
                && fato.atleta() != null
                && !fato.atleta().isBlank()) {
            atleta = nomes.atletaDoClube(clubeId, fonteId, fato.atleta(), agora).orElse(null);
        }
        return new Ligacao(time, atleta);
    }

    private static RegistroDeFatos.FatoDoTexto paraRegistro(FatoCandidato c) {
        return new RegistroDeFatos.FatoDoTexto(c.fato(), c.url(), c.especulado());
    }

    private void gravar(UUID clubeId, Runnable acao) {
        contexto.executarComo(
                clubeId,
                () -> transacao.execute(s -> {
                    acao.run();
                    return null;
                }));
    }

    private Instant agora() {
        return Instant.now(relogio);
    }
}
