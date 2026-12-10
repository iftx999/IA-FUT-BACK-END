package br.com.gestaofutebol.carga.aplicacao;

import br.com.gestaofutebol.carga.dominio.Participacao;
import br.com.gestaofutebol.carga.dominio.Substituicao;
import java.util.List;
import java.util.UUID;

/**
 * Minutos de cada atleta na partida.
 *
 * @param duracaoRegistrada falso = vale a duração padrão
 * @param inconsistencia preenchida quando as substituições gravadas não batem mais com a escalação
 *     (ela foi mudada depois): os minutos saem só da escalação até a minutagem ser corrigida
 */
public record MinutosDaPartida(
        UUID partidaId,
        boolean comEscalacao,
        boolean podeRegistrar,
        int duracao,
        boolean duracaoRegistrada,
        List<Participacao> participacoes,
        List<Substituicao> substituicoes,
        List<UUID> reservas,
        String inconsistencia) {}
