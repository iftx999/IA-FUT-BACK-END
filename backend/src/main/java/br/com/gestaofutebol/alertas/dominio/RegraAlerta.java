package br.com.gestaofutebol.alertas.dominio;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Quem recebe cada tipo de alerta e com que prioridade, por clube. Sem regra gravada vale a padrão
 * da T010 e da T018 (tabelas de alertas das tarefas); o gestor pode mudar prioridade, destinatários ou desligar.
 */
public record RegraAlerta(
        UUID clubeId, TipoAlerta tipo, Prioridade prioridade, Set<Perfil> destinatarios, boolean ativa) {

    public RegraAlerta {
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(prioridade);
        if (destinatarios == null || destinatarios.isEmpty()) {
            throw new IllegalArgumentException("a regra precisa de ao menos um perfil destinatário");
        }
        destinatarios = Set.copyOf(destinatarios);
    }

    public static RegraAlerta padrao(UUID clubeId, TipoAlerta tipo) {
        return switch (tipo) {
            case PENDURADO ->
                new RegraAlerta(
                        clubeId, tipo, Prioridade.ATENCAO, EnumSet.of(Perfil.COMISSAO_TECNICA, Perfil.GESTOR), true);
            case SUSPENSAO ->
                new RegraAlerta(
                        clubeId, tipo, Prioridade.CRITICO, EnumSet.of(Perfil.COMISSAO_TECNICA, Perfil.GESTOR), true);
            case LESAO ->
                new RegraAlerta(
                        clubeId, tipo, Prioridade.CRITICO, EnumSet.of(Perfil.MEDICO, Perfil.COMISSAO_TECNICA), true);
            case RETORNO ->
                new RegraAlerta(
                        clubeId,
                        tipo,
                        Prioridade.INFORMATIVO,
                        EnumSet.of(Perfil.MEDICO, Perfil.COMISSAO_TECNICA),
                        true);
            // T018: atenção por padrão (crítico ignoraria o horário silencioso); o gestor pode subir.
            case FADIGA ->
                new RegraAlerta(
                        clubeId,
                        tipo,
                        Prioridade.ATENCAO,
                        EnumSet.of(Perfil.PREPARACAO_FISICA, Perfil.COMISSAO_TECNICA),
                        true);
            case FALHA_DE_COLETA, FONTES_EM_CONFLITO, RELATORIO_AUTOMATICO ->
                new RegraAlerta(clubeId, tipo, Prioridade.ATENCAO, EnumSet.of(Perfil.ANALISTA), true);
            // T029 (docs/05): a escalação provável do adversário mudou.
            case ESCALACAO ->
                new RegraAlerta(clubeId, tipo, Prioridade.ATENCAO, EnumSet.of(Perfil.COMISSAO_TECNICA), true);
            // T031: quem responde pelo custo.
            case LIMITE_WHATSAPP -> new RegraAlerta(clubeId, tipo, Prioridade.ATENCAO, EnumSet.of(Perfil.GESTOR), true);
            // T026: relatório pronto e atualizado são informativos, para a comissão e o gestor.
            case RELATORIO_PRONTO, RELATORIO_ATUALIZADO ->
                new RegraAlerta(
                        clubeId,
                        tipo,
                        Prioridade.INFORMATIVO,
                        EnumSet.of(Perfil.COMISSAO_TECNICA, Perfil.GESTOR),
                        true);
        };
    }
}
