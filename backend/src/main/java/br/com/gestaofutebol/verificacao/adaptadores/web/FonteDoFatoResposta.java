package br.com.gestaofutebol.verificacao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.util.UUID;

public record FonteDoFatoResposta(UUID id, String nome, TipoDeFonte tipo) {}
