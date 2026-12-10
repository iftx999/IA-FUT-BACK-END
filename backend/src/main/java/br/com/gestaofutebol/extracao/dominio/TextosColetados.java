package br.com.gestaofutebol.extracao.dominio;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Textos a extrair, por clube. Um item da fonte entra uma vez só (fonte + chave). */
public interface TextosColetados {

    /** @return quantos itens eram novos */
    int guardarNovos(UUID clubeId, UUID fonteId, UUID coletaId, List<ItemDeTexto> itens, Instant agora);

    /** Os mais antigos primeiro. */
    List<TextoColetado> pendentes(UUID clubeId, int limite);

    /** Extração concluída: guarda o resultado e apaga o texto. */
    void concluir(UUID clubeId, UUID id, int fatos, String modelo, String versaoPrompt, Instant agora);

    /** A IA estava fora; o texto fica pendente para a próxima rodada. */
    void adiar(UUID clubeId, UUID id, String erro);

    /** Não dá para extrair (resposta rejeitada, tentativas esgotadas): apaga o texto. */
    void falhar(UUID clubeId, UUID id, String erro, Instant agora);

    List<UUID> clubesComPendentes();
}
