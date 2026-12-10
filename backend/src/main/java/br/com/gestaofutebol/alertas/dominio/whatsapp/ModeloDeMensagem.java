package br.com.gestaofutebol.alertas.dominio.whatsapp;

import br.com.gestaofutebol.alertas.dominio.Notificacao;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Modelos de mensagem, um por tipo de alerta. O texto precisa estar cadastrado e aprovado no provedor
 * com o mesmo nome (lista em {@code docs/whatsapp-modelos.md}). {{1}} é o título do alerta e {{2}}, quando
 * existe, a mensagem. Onde a mensagem pode ser longa ou trazer detalhe que deve ficar no app, só vai o
 * título. O botão abre a tela do alerta.
 */
public enum ModeloDeMensagem {
    PENDURADO(TipoAlerta.PENDURADO, "gf_pendurado", "Cartões: {{1}}. {{2}}"),
    SUSPENSAO(TipoAlerta.SUSPENSAO, "gf_suspensao", "Cartões: {{1}}. {{2}}"),
    LESAO(TipoAlerta.LESAO, "gf_disponibilidade", "Disponibilidade do elenco: {{1}}. {{2}}"),
    RETORNO(TipoAlerta.RETORNO, "gf_retorno", "Disponibilidade do elenco: {{1}}. {{2}}"),
    FADIGA(TipoAlerta.FADIGA, "gf_fadiga", "Carga do elenco: {{1}}. O motivo está no app."),
    FALHA_DE_COLETA(TipoAlerta.FALHA_DE_COLETA, "gf_falha_de_coleta", "Coleta de dados: {{1}}. Detalhes no app."),
    FONTES_EM_CONFLITO(TipoAlerta.FONTES_EM_CONFLITO, "gf_fontes_em_conflito", "Dados: {{1}}. Confira no app."),
    RELATORIO_PRONTO(TipoAlerta.RELATORIO_PRONTO, "gf_relatorio_pronto", "{{1}}. {{2}} Leia o relatório no app."),
    RELATORIO_ATUALIZADO(TipoAlerta.RELATORIO_ATUALIZADO, "gf_relatorio_atualizado", "{{1}}. Veja no app o que mudou."),
    RELATORIO_AUTOMATICO(
            TipoAlerta.RELATORIO_AUTOMATICO, "gf_relatorio_pendente", "Relatório automático: {{1}}. Detalhes no app."),
    ESCALACAO(TipoAlerta.ESCALACAO, "gf_escalacao", "Próximo adversário: {{1}}. {{2}}");

    /** Mensagem de autenticação: o texto é fixo do WhatsApp, só o código varia. */
    public static final String CODIGO_DE_CONFIRMACAO = "gf_codigo";

    public static final String IDIOMA = "pt_BR";

    static final String ABERTURA = "Gestão de Futebol. ";
    static final String RODAPE = " Para parar de receber, responda SAIR.";
    static final int PARAMETRO_MAXIMO = 300;

    private final TipoAlerta tipo;
    private final String nome;
    private final String miolo;

    ModeloDeMensagem(TipoAlerta tipo, String nome, String miolo) {
        this.tipo = tipo;
        this.nome = nome;
        this.miolo = miolo;
    }

    /** Vazio para o tipo que não sai por WhatsApp (o aviso do próprio limite de mensagens). */
    public static Optional<ModeloDeMensagem> de(TipoAlerta tipo) {
        return Arrays.stream(values()).filter(m -> m.tipo == tipo).findFirst();
    }

    public String nome() {
        return nome;
    }

    public TipoAlerta tipo() {
        return tipo;
    }

    /** Texto a cadastrar no provedor. */
    public String texto() {
        return ABERTURA + miolo + RODAPE;
    }

    public List<String> parametros(Notificacao n) {
        return miolo.contains("{{2}}")
                ? List.of(limpar(n.titulo()), limpar(n.mensagem()))
                : List.of(limpar(n.titulo()));
    }

    /** Parte final do endereço do botão ("https://app/{{1}}"). */
    public static String botao(Notificacao n) {
        String link = n.link() == null ? "/notificacoes" : n.link();
        return link.substring(1);
    }

    /** Como o usuário lê a mensagem. */
    public String renderizar(Notificacao n) {
        String texto = texto();
        List<String> parametros = parametros(n);
        for (int i = 0; i < parametros.size(); i++) {
            texto = texto.replace("{{" + (i + 1) + "}}", parametros.get(i));
        }
        return texto;
    }

    /** O provedor recusa quebra de linha e espaços seguidos no parâmetro. */
    private static String limpar(String texto) {
        String limpo = texto.replaceAll("\\s+", " ").strip();
        return limpo.length() <= PARAMETRO_MAXIMO ? limpo : limpo.substring(0, PARAMETRO_MAXIMO - 1) + "…";
    }
}
