package br.com.gestaofutebol.ia.dominio;

import java.util.List;

/**
 * Fatos que o serviço extraiu e validou (o trecho de cada um existe no texto).
 *
 * @param versaoPrompt versão do prompt usada, ex.: {@code extrair-fatos@v1}
 * @param tentativas quantas chamadas ao LLM foram precisas
 */
public record FatosExtraidos(List<FatoExtraido> fatos, String modelo, String versaoPrompt, int tentativas) {

    public FatosExtraidos {
        fatos = List.copyOf(fatos);
    }

    /**
     * @param tipo LESAO, SUSPENSAO, RETORNO, PROVAVEL_ESCALACAO ou MUDANCA_TATICA
     * @param valor o dado do fato (formação, escalação, prazo), ou nulo
     * @param certeza AFIRMADO ou ESPECULADO
     */
    public record FatoExtraido(
            String tipo, String atleta, String time, String descricao, String valor, String trecho, String certeza) {}
}
