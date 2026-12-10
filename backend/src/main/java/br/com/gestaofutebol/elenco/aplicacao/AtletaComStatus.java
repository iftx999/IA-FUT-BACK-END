package br.com.gestaofutebol.elenco.aplicacao;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.StatusAtleta;

public record AtletaComStatus(Atleta atleta, StatusAtleta status) {}
