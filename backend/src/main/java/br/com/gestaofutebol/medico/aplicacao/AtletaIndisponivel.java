package br.com.gestaofutebol.medico.aplicacao;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.medico.dominio.IndisponibilidadeMedica;

/** Atleta com lesão em aberto, como os perfis não médicos o veem: sem dado clínico. */
public record AtletaIndisponivel(Atleta atleta, IndisponibilidadeMedica indisponibilidade) {}
