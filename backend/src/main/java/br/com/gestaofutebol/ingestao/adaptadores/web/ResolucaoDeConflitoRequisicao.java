package br.com.gestaofutebol.ingestao.adaptadores.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nome da fonte cujo valor está certo, como aparece no conflito. */
public record ResolucaoDeConflitoRequisicao(
        @NotBlank @Size(max = 200) String fonte) {}
