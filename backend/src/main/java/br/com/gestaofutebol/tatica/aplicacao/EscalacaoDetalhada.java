package br.com.gestaofutebol.tatica.aplicacao;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.tatica.dominio.Escalacao;
import java.util.List;

/** Escalação com os atletas já resolvidos, titulares na ordem das vagas. */
public record EscalacaoDetalhada(Escalacao escalacao, List<Atleta> titulares, List<Atleta> reservas) {}
