package br.com.gestaofutebol.fadiga.dominio;

import java.util.UUID;

/** O clube salvou novas regras de fadiga (evento dentro do processo: o monitor reavalia). */
public record RegrasDeFadigaAlteradas(UUID clubeId) {}
