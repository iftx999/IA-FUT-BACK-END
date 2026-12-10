package br.com.gestaofutebol.medico.aplicacao;

import br.com.gestaofutebol.medico.dominio.AcessoDadoMedico;

/** Registro da trilha com os nomes para exibição. */
public record AcessoDetalhado(AcessoDadoMedico acesso, String usuarioNome, String atletaNome) {}
