package br.com.gestaofutebol.verificacao.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FatosVerificados {

    /**
     * Resultado do registro.
     *
     * @param novo a fonte trouxe o fato pela primeira vez
     * @param valorAlterado o valor gravado mudou (coleta mais nova com outro valor)
     * @param assuntoAnterior assunto antes desta coleta (pode ter mudado: partida encerrada, atleta ligado)
     */
    record Registro(UUID id, boolean novo, boolean valorAlterado, String assuntoAnterior) {}

    /**
     * Grava o fato da fonte ou atualiza o que já existe com a mesma chave. Valor, assunto e origem só
     * são trocados se a coleta não for mais antiga que a já registrada (reimportar uma coleta velha não
     * faz o fato voltar no tempo). Liga a coleta ao fato em qualquer caso. A confiança inicial só vale
     * para fato novo: depois quem decide é a verificação cruzada.
     *
     * @param assunto nulo se o fato não é comparável com outras fontes
     */
    Registro registrar(
            UUID clubeId,
            UUID fonteId,
            UUID coletaId,
            String url,
            Instant coletadoEm,
            NivelDeConfianca confianca,
            NovoFato fato,
            AssuntoDoFato assunto,
            boolean especulado,
            Instant referenciaEm,
            BigDecimal peso,
            Instant agora);

    /** Assuntos (não nulos) destes fatos. */
    List<String> assuntosDe(UUID clubeId, Collection<UUID> fatos);

    /** Assuntos dos fatos da fonte. */
    List<String> assuntosDaFonte(UUID clubeId, UUID fonteId);

    /** Todos os fatos do assunto, com a fonte como está agora (ativa, peso). */
    List<FatoParaVerificar> doAssunto(UUID clubeId, String assunto);

    /** Grava o resultado da verificação cruzada. */
    void aplicar(UUID clubeId, UUID fatoId, VerificacaoCruzada.Avaliacao avaliacao, BigDecimal peso, Instant agora);

    /**
     * Marca (ou desmarca) para reavaliação os fatos da fonte.
     *
     * @return fatos que mudaram
     */
    List<UUID> marcarReavaliacao(UUID clubeId, UUID fonteId, boolean reavaliar);

    void registrarHistorico(UUID clubeId, HistoricoDoFato historico);

    /** Do mais antigo ao mais recente. */
    List<HistoricoDoFato> historico(UUID clubeId, UUID fatoId);

    /** Outros fatos do mesmo assunto, de qualquer fonte, do mais recente. */
    List<FatoVerificado> relacionados(UUID clubeId, UUID fatoId);

    Pagina<FatoVerificado> buscar(UUID clubeId, FiltroDeFatos filtro, PedidoPagina pedido);

    Optional<FatoVerificado> porId(UUID clubeId, UUID id);

    /** Coletas que trouxeram o fato, da mais recente. */
    List<UUID> coletasDe(UUID clubeId, UUID fatoId);

    /** Fatos destes ids (ids de outro clube ou inexistentes são ignorados). Uma consulta, sem N+1. */
    List<FatoVerificado> porIds(UUID clubeId, Collection<UUID> ids);

    /** Fatos que alimentaram estes itens do sistema (partidas, cartões). */
    List<FatoVerificado> porEntidades(UUID clubeId, Collection<UUID> entidades);

    /** Fatos dos tipos informados ligados a estas partidas, do mais recente para o mais antigo. */
    List<FatoVerificado> dasPartidas(UUID clubeId, Collection<UUID> partidas, Collection<TipoDeFato> tipos);

    /** Fatos dos tipos informados que citam o time, do mais recente para o mais antigo. */
    List<FatoVerificado> doTime(UUID clubeId, UUID timeId, Collection<TipoDeFato> tipos);
}
