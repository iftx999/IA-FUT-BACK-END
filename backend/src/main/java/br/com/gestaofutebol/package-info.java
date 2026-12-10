/**
 * Monólito modular. Cada módulo de negócio (elenco, disciplina, medico, calendario, alertas...) é um
 * subpacote com a mesma organização hexagonal:
 *
 * <ul>
 *   <li>{@code dominio}: regras de negócio puras, sem dependência de framework, e portas (interfaces).
 *   <li>{@code aplicacao}: casos de uso; orquestram o domínio e controlam a transação.
 *   <li>{@code adaptadores}: implementações das portas (web, persistência, provedores externos).
 * </ul>
 *
 * <p>O pacote {@code compartilhado} guarda o que é transversal aos módulos.
 */
package br.com.gestaofutebol;
