/**
 * Integração com o serviço de IA (T021, ADR 0013): extração de fatos e redação de relatório, sempre com
 * resposta validada pelo serviço. O back-end só fala com a porta {@link
 * br.com.gestaofutebol.ia.dominio.ServicoDeIa}; dado clínico nunca entra nos pedidos (ADR 0006).
 */
package br.com.gestaofutebol.ia;
