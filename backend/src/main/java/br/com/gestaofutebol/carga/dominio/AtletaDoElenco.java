package br.com.gestaofutebol.carga.dominio;

import java.util.UUID;

/** Atleta ativo do clube, como a carga o vê. */
public record AtletaDoElenco(UUID id, String nome, String posicao, String nomeBusca) {}
