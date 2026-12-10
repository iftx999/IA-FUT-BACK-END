package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.adversario.dominio.PlanoDoRelatorio.SecaoPlanejada;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.Afirmacao;
import br.com.gestaofutebol.adversario.dominio.RelatorioDoAdversario.SecaoEscrita;
import br.com.gestaofutebol.ia.dominio.NumerosDoTexto;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Última barreira antes de publicar o relatório (T025). O serviço de IA já valida, mas o back-end confere
 * de novo contra o plano, sem confiar na resposta:
 *
 * <ul>
 *   <li>parágrafo sem citação (ou sem texto) é removido: afirmação sem fato não entra;
 *   <li>no cruzamento com o seu elenco (T030), sugestão que não cita nenhum item do cruzamento é removida:
 *       sem fundamento calculado, não entra;
 *   <li>citação de item que não existe, número que não está nos itens citados, seção fora do plano,
 *       repetida ou faltando: o relatório inteiro é recusado e não é publicado.
 * </ul>
 *
 * Números: "1,5" e "1.5" valem o mesmo; "4-3-3" são os números 4 e 3. A regra é a mesma do serviço de
 * IA ({@code ia_service.tarefas.texto.numeros}).
 */
public final class ValidacaoDoRelatorio {

    /** O relatório não passou: nada é publicado. Os motivos não trazem o texto do LLM. */
    public static final class RelatorioRecusadoException extends RuntimeException {

        private final List<String> motivos;

        public RelatorioRecusadoException(List<String> motivos) {
            super("relatório recusado na validação: " + String.join("; ", motivos));
            this.motivos = List.copyOf(motivos);
        }

        public List<String> motivos() {
            return motivos;
        }
    }

    /**
     * @param redigido nulo quando nenhuma seção tinha itens e o LLM não foi chamado
     * @throws RelatorioRecusadoException se algo não bate com o plano
     */
    public RelatorioDoAdversario validar(PlanoDoRelatorio plano, RelatorioRedigido redigido) {
        List<String> motivos = new ArrayList<>();
        Map<SecaoDoRelatorio, List<Afirmacao>> escritas = new HashMap<>();
        Set<SecaoDoRelatorio> pedidas = new HashSet<>();
        plano.paraRedigir().forEach(s -> pedidas.add(s.secao()));
        int removidos = 0;

        List<RelatorioRedigido.Secao> recebidas = redigido == null ? List.of() : redigido.secoes();
        for (int s = 0; s < recebidas.size(); s++) {
            RelatorioRedigido.Secao secao = recebidas.get(s);
            Optional<SecaoDoRelatorio> codigo = codigo(secao.codigo());
            if (codigo.isEmpty() || !pedidas.contains(codigo.get())) {
                motivos.add("secoes." + s + ": seção não pedida");
                continue;
            }
            if (escritas.containsKey(codigo.get())) {
                motivos.add("secoes." + s + ": seção repetida (" + codigo.get() + ")");
                continue;
            }
            List<Afirmacao> afirmacoes = new ArrayList<>();
            for (int p = 0; p < secao.paragrafos().size(); p++) {
                RelatorioRedigido.Paragrafo paragrafo = secao.paragrafos().get(p);
                String onde = "secoes." + s + ".paragrafos." + p;
                if (paragrafo.texto() == null
                        || paragrafo.texto().isBlank()
                        || paragrafo.citacoes().isEmpty()) {
                    removidos++;
                    continue;
                }
                List<ItemDoRelatorio> citados = new ArrayList<>();
                List<String> desconhecidos = new ArrayList<>();
                for (String id : paragrafo.citacoes()) {
                    plano.item(id).ifPresentOrElse(citados::add, () -> desconhecidos.add(id));
                }
                if (!desconhecidos.isEmpty()) {
                    motivos.add(onde + ": cita item que não está no dossiê");
                    continue;
                }
                if (codigo.get() == SecaoDoRelatorio.CRUZAMENTO
                        && citados.stream().noneMatch(i -> i.secao() == SecaoDoRelatorio.CRUZAMENTO)) {
                    removidos++;
                    continue;
                }
                Set<String> permitidos = new HashSet<>();
                citados.forEach(i -> permitidos.addAll(NumerosDoTexto.de(i.descricao())));
                Set<String> inventados = new TreeSet<>(NumerosDoTexto.de(paragrafo.texto()));
                inventados.removeAll(permitidos);
                if (!inventados.isEmpty()) {
                    motivos.add(
                            onde + ": número que não está nos itens citados (" + String.join(", ", inventados) + ")");
                    continue;
                }
                afirmacoes.add(new Afirmacao(
                        paragrafo.texto().strip(),
                        Selos.maisFraco(
                                citados.stream().map(ItemDoRelatorio::selo).toList()),
                        paragrafo.citacoes().stream().distinct().toList()));
            }
            escritas.put(codigo.get(), afirmacoes);
        }
        for (SecaoDoRelatorio pedida : pedidas) {
            if (escritas.getOrDefault(pedida, List.of()).isEmpty()) {
                motivos.add("seção " + pedida + " tem dados e ficou sem afirmação válida");
            }
        }
        if (!motivos.isEmpty()) {
            throw new RelatorioRecusadoException(motivos);
        }

        List<SecaoEscrita> secoes = new ArrayList<>();
        for (SecaoPlanejada s : plano.secoes()) {
            secoes.add(new SecaoEscrita(
                    s.secao(), s.secao().titulo(), escritas.getOrDefault(s.secao(), List.of()), s.semDado()));
        }
        DossieDoAdversario d = plano.dossie().dossie();
        return new RelatorioDoAdversario(
                RelatorioDoAdversario.FORMATO_ATUAL,
                d.partidaId(),
                plano.dossie().id(),
                plano.dossie().versao(),
                d.adversarioId(),
                d.adversarioNome(),
                secoes,
                plano.itens(),
                redigido == null ? null : redigido.modelo(),
                redigido == null ? null : redigido.versaoPrompt(),
                redigido == null ? 0 : redigido.tentativas(),
                removidos);
    }

    private static Optional<SecaoDoRelatorio> codigo(String codigo) {
        try {
            return Optional.of(SecaoDoRelatorio.valueOf(codigo));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }
}
