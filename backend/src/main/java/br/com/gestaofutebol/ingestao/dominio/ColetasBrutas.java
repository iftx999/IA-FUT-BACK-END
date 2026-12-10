package br.com.gestaofutebol.ingestao.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ColetasBrutas {

    /**
     * Reserva a janela (fonte, partida, antecedência). Vazio se ela já foi reservada antes, aqui ou em
     * outra instância: cada janela roda uma vez só.
     */
    Optional<UUID> reservar(UUID clubeId, UUID fonteId, JanelaDeColeta janela, Instant agora);

    void concluir(UUID coletaId, DadoBruto dado, int tentativas, Instant agora);

    void falhar(UUID coletaId, String erro, int tentativas, Instant agora);

    Optional<ColetaBruta> porId(UUID clubeId, UUID coletaId);

    Optional<byte[]> conteudo(UUID clubeId, UUID coletaId);

    /** Concluídas ou falhas cujo evento não foi confirmado como publicado até {@code antesDe}. */
    List<ColetaBruta> comEventoPendente(UUID clubeId, Instant antesDe);

    void marcarEventoPublicado(UUID coletaId, Instant agora);

    /** Coletas da fonte que falharam depois da última concluída, da mais antiga. */
    List<ColetaBruta> falhasSeguidas(UUID clubeId, UUID fonteId);

    /** Coletas do clube, da mais recente; {@code fonteId} nulo = todas as fontes. */
    Pagina<ColetaBruta> listar(UUID clubeId, UUID fonteId, PedidoPagina pedido);

    /**
     * Nova coleta da mesma janela, pedida à mão (T019). Não conflita com a janela agendada.
     *
     * @return id da nova coleta, em andamento
     */
    UUID reservarReexecucao(ColetaBruta original, Instant agora);

    /** Números das coletas de cada fonte do clube; "recentes" = terminadas a partir de {@code desde}. */
    Map<UUID, EstatisticasDaFonte> estatisticas(UUID clubeId, Instant desde);
}
