package br.com.gestaofutebol.alertas.dominio;

/** Tipos de alerta: fase 1 (T010), fase 2 (T018) e adversário (T026 e T029) e limite do WhatsApp (T031). */
public enum TipoAlerta {
    PENDURADO("Pendurado"),
    SUSPENSAO("Suspensão confirmada"),
    LESAO("Lesão"),
    RETORNO("Retorno de lesão"),
    FADIGA("Fadiga"),
    FALHA_DE_COLETA("Falha de coleta"),
    FONTES_EM_CONFLITO("Fontes em conflito"),
    RELATORIO_PRONTO("Relatório do adversário pronto"),
    RELATORIO_ATUALIZADO("Relatório do adversário atualizado"),
    RELATORIO_AUTOMATICO("Pendência no relatório automático"),
    ESCALACAO("Mudança na escalação provável"),
    LIMITE_WHATSAPP("Limite de mensagens do WhatsApp");

    private final String rotulo;

    TipoAlerta(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
