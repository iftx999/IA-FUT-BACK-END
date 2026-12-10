package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.ia.dominio.ExplicacaoRedigida;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.PedidoDeExplicacao;
import br.com.gestaofutebol.ia.dominio.PedidoDeExtracao;
import br.com.gestaofutebol.ia.dominio.PedidoDeRelatorio;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido;
import br.com.gestaofutebol.ia.dominio.SaudeDaIa;
import br.com.gestaofutebol.ia.dominio.ServicoDeIa;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Primary;

/**
 * Serviço de IA dos testes de integração: nunca chama o serviço real. Responde o que o teste programar
 * (por padrão, nenhum fato) e guarda os pedidos.
 */
@TestComponent
@Primary
public class IaProgramavel implements ServicoDeIa {

    private static final Function<PedidoDeExtracao, FatosExtraidos> SEM_FATOS =
            p -> new FatosExtraidos(List.of(), "simulado", "extrair-fatos@v2", 1);

    /** Como o LLM simulado do serviço: um parágrafo por item, com o texto do item, citando-o. */
    public static final Function<PedidoDeRelatorio, RelatorioRedigido> RASCUNHO_LITERAL = p -> new RelatorioRedigido(
            p.secoes().stream()
                    .map(s -> new RelatorioRedigido.Secao(
                            s.codigo(),
                            s.itens().stream()
                                    .map(i -> new RelatorioRedigido.Paragrafo(i.descricao(), List.of(i.id())))
                                    .toList()))
                    .toList(),
            "simulado",
            "gerar-relatorio@v2",
            1);

    /** Como o LLM simulado: um parágrafo por item, com o texto do item. */
    private static final Function<PedidoDeExplicacao, ExplicacaoRedigida> EXPLICACAO_LITERAL =
            p -> new ExplicacaoRedigida(
                    p.itens().stream()
                            .map(i -> new ExplicacaoRedigida.Paragrafo(i.descricao(), List.of(i.id())))
                            .toList(),
                    "simulado",
                    "explicar-cenario@v1",
                    1);

    private volatile Function<PedidoDeExplicacao, ExplicacaoRedigida> explicacao = EXPLICACAO_LITERAL;
    private final List<PedidoDeExplicacao> pedidosDeExplicacao = new CopyOnWriteArrayList<>();
    private volatile Function<PedidoDeExtracao, FatosExtraidos> extracao = SEM_FATOS;
    private volatile Function<PedidoDeRelatorio, RelatorioRedigido> relatorio = RASCUNHO_LITERAL;
    private final List<PedidoDeExtracao> pedidos = new CopyOnWriteArrayList<>();
    private final List<PedidoDeRelatorio> pedidosDeRelatorio = new CopyOnWriteArrayList<>();

    public void extrairCom(Function<PedidoDeExtracao, FatosExtraidos> resposta) {
        this.extracao = resposta;
    }

    public void relatarCom(Function<PedidoDeRelatorio, RelatorioRedigido> resposta) {
        this.relatorio = resposta;
    }

    public void explicarCom(Function<PedidoDeExplicacao, ExplicacaoRedigida> resposta) {
        this.explicacao = resposta;
    }

    public List<PedidoDeExplicacao> pedidosDeExplicacao() {
        return List.copyOf(pedidosDeExplicacao);
    }

    public void limpar() {
        explicacao = EXPLICACAO_LITERAL;
        pedidosDeExplicacao.clear();
        extracao = SEM_FATOS;
        relatorio = RASCUNHO_LITERAL;
        pedidos.clear();
        pedidosDeRelatorio.clear();
    }

    public List<PedidoDeRelatorio> pedidosDeRelatorio() {
        return List.copyOf(pedidosDeRelatorio);
    }

    public List<PedidoDeExtracao> pedidos() {
        return List.copyOf(pedidos);
    }

    @Override
    public FatosExtraidos extrairFatos(PedidoDeExtracao pedido) {
        pedidos.add(pedido);
        return extracao.apply(pedido);
    }

    @Override
    public RelatorioRedigido gerarRelatorio(PedidoDeRelatorio pedido) {
        pedidosDeRelatorio.add(pedido);
        return relatorio.apply(pedido);
    }

    @Override
    public ExplicacaoRedigida explicarCenario(PedidoDeExplicacao pedido) {
        pedidosDeExplicacao.add(pedido);
        return explicacao.apply(pedido);
    }

    @Override
    public SaudeDaIa saude() {
        throw new UnsupportedOperationException("saúde não usada nos testes de integração");
    }
}
