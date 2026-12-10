package br.com.gestaofutebol.verificacao.aplicacao;

import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.verificacao.dominio.AssuntoDoFato;
import br.com.gestaofutebol.verificacao.dominio.AtribuicaoDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.EventoDoHistorico;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados;
import br.com.gestaofutebol.verificacao.dominio.FatosVerificados.Registro;
import br.com.gestaofutebol.verificacao.dominio.HistoricoDoFato;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.NovoFato;
import br.com.gestaofutebol.verificacao.dominio.UrlPublica;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Transforma o que saiu de uma coleta em fatos verificados (T014): origem (fonte, coleta, URL pública),
 * data, confiança inicial pela fonte e histórico. Depois a verificação cruzada (T023) recalcula a
 * confiança dos assuntos tocados. Uso interno da importação e da extração, na transação e no contexto
 * do clube da coleta.
 */
@Component
public class RegistroDeFatos {

    private final FatosVerificados fatos;
    private final VerificacaoDeFatos verificacao;

    public RegistroDeFatos(FatosVerificados fatos, VerificacaoDeFatos verificacao) {
        this.fatos = fatos;
        this.verificacao = verificacao;
    }

    /**
     * Fato extraído de texto (T022): a URL é a da matéria, não a do feed.
     *
     * @param especulado o texto fala em possibilidade; nunca passa de RUMOR, mesmo vindo de fonte oficial
     */
    public record FatoDoTexto(NovoFato fato, String url, boolean especulado) {}

    /** @return ids dos fatos, na ordem recebida */
    public List<UUID> registrarDoTexto(FonteDados fonte, ColetaBruta coleta, List<FatoDoTexto> novos, Instant agora) {
        conferir(fonte, coleta);
        Instant coletadoEm = coletadoEm(coleta);
        var registrados = novos.stream()
                .map(f -> registrar(
                        fonte,
                        coleta,
                        UrlPublica.de(f.url())
                                .or(() -> UrlPublica.de(fonte.url()))
                                .orElse(null),
                        coletadoEm,
                        publicadoEm(f.fato()) == null ? coletadoEm : publicadoEm(f.fato()),
                        f.fato(),
                        f.especulado(),
                        agora))
                .toList();
        return verificar(coleta.clubeId(), registrados, agora);
    }

    /** @return ids dos fatos, na ordem recebida */
    public List<UUID> registrar(FonteDados fonte, ColetaBruta coleta, List<NovoFato> novos, Instant agora) {
        conferir(fonte, coleta);
        String url = UrlPublica.de(coleta.urlDeOrigem())
                .or(() -> UrlPublica.de(fonte.url()))
                .orElse(null);
        Instant coletadoEm = coletadoEm(coleta);
        var registrados = novos.stream()
                .map(f -> registrar(fonte, coleta, url, coletadoEm, coletadoEm, f, false, agora))
                .toList();
        return verificar(coleta.clubeId(), registrados, agora);
    }

    private Registro registrar(
            FonteDados fonte,
            ColetaBruta coleta,
            String url,
            Instant coletadoEm,
            Instant referenciaEm,
            NovoFato fato,
            boolean especulado,
            Instant agora) {
        NivelDeConfianca inicial = especulado ? NivelDeConfianca.RUMOR : AtribuicaoDeConfianca.inicial(fonte.tipo());
        Registro r = fatos.registrar(
                coleta.clubeId(),
                fonte.id(),
                coleta.id(),
                url,
                coletadoEm,
                inicial,
                fato,
                AssuntoDoFato.de(fato).orElse(null),
                especulado,
                referenciaEm,
                fonte.pesoDeConfianca(),
                agora);
        if (r.novo()) {
            fatos.registrarHistorico(
                    coleta.clubeId(),
                    new HistoricoDoFato(
                            r.id(),
                            agora,
                            EventoDoHistorico.REGISTRADO,
                            inicial,
                            null,
                            "Trazido pela fonte " + fonte.nome()));
        } else if (r.valorAlterado()) {
            fatos.porId(coleta.clubeId(), r.id())
                    .ifPresent(f -> fatos.registrarHistorico(
                            coleta.clubeId(),
                            new HistoricoDoFato(
                                    r.id(),
                                    agora,
                                    EventoDoHistorico.ATUALIZADO,
                                    f.confianca(),
                                    f.situacao(),
                                    "Nova coleta de " + fonte.nome() + ": " + f.descricao())));
        }
        return r;
    }

    private List<UUID> verificar(UUID clubeId, List<Registro> registrados, Instant agora) {
        List<UUID> ids = registrados.stream().map(Registro::id).toList();
        Set<String> anteriores = new LinkedHashSet<>();
        registrados.forEach(r -> anteriores.add(r.assuntoAnterior()));
        verificacao.reavaliar(clubeId, new ArrayList<>(new LinkedHashSet<>(ids)), anteriores, agora);
        return ids;
    }

    private static void conferir(FonteDados fonte, ColetaBruta coleta) {
        if (!fonte.id().equals(coleta.fonteId()) || !fonte.clubeId().equals(coleta.clubeId())) {
            throw new IllegalArgumentException("a coleta não é desta fonte");
        }
    }

    private static Instant coletadoEm(ColetaBruta coleta) {
        return coleta.concluidaEm() != null ? coleta.concluidaEm() : coleta.iniciadaEm();
    }

    private static Instant publicadoEm(NovoFato fato) {
        String valor = fato.valor().get("publicadoEm");
        if (valor == null) {
            return null;
        }
        try {
            return Instant.parse(valor);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
