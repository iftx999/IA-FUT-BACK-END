package br.com.gestaofutebol.ia.dominio;

import java.util.Map;

/** @param prompts versão atual de cada prompt, por tarefa */
public record SaudeDaIa(String status, String provedor, String modelo, Map<String, String> prompts) {}
