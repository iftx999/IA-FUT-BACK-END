package br.com.gestaofutebol.ia.dominio;

/**
 * Porta para o serviço de IA. As respostas já chegam validadas: resposta malformada do LLM vira {@link
 * RespostaDaIaRejeitadaException} e nunca é devolvida como dado.
 *
 * <p>Quem monta os pedidos garante que não há dado clínico neles: só status do atleta (ADR 0006).
 */
public interface ServicoDeIa {

    FatosExtraidos extrairFatos(PedidoDeExtracao pedido);

    RelatorioRedigido gerarRelatorio(PedidoDeRelatorio pedido);

    ExplicacaoRedigida explicarCenario(PedidoDeExplicacao pedido);

    SaudeDaIa saude();
}
