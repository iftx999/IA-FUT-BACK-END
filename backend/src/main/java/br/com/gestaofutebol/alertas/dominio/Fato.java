package br.com.gestaofutebol.alertas.dominio;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Algo que aconteceu e pode gerar alerta. É a entrada do motor, traduzida de um evento da fila (ADR
 * 0007 e 0010). Nenhum fato carrega dado clínico: lesão e retorno trazem só o atleta, a situação e
 * a previsão de retorno em nível de data.
 */
public sealed interface Fato {

    DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    UUID clubeId();

    /** Nulo quando o alerta não é de um atleta (coleta, conflito de fontes). */
    UUID atletaId();

    TipoAlerta tipo();

    /** Identifica o fato para deduplicação: o mesmo fato nunca gera dois alertas ao mesmo usuário. */
    String chave();

    String titulo();

    String mensagem();

    /** Caminho no app que o alerta abre, ou nulo. */
    default String link() {
        return null;
    }

    int TITULO_MAXIMO = 200;
    int MENSAGEM_MAXIMA = 1000;

    private static String cortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
    }

    private static String previsao(LocalDate data) {
        return data == null ? "Sem previsão de retorno." : "Previsão de retorno: " + DATA.format(data) + ".";
    }

    /** Ficou a um amarelo da suspensão na competição. {@code fatoId}: o cartão que causou. */
    record AtletaPendurado(UUID clubeId, UUID atletaId, String atleta, String competicao, UUID fatoId) implements Fato {
        public TipoAlerta tipo() {
            return TipoAlerta.PENDURADO;
        }

        public String chave() {
            return "PENDURADO:" + atletaId + ":" + fatoId;
        }

        public String titulo() {
            return atleta + " está pendurado";
        }

        public String mensagem() {
            return "Mais um amarelo em " + competicao + " e cumpre suspensão.";
        }
    }

    /** Passou a SUSPENSO (acúmulo de amarelos ou expulsão). */
    record SuspensaoConfirmada(UUID clubeId, UUID atletaId, String atleta, String competicao, int jogos, UUID fatoId)
            implements Fato {
        public TipoAlerta tipo() {
            return TipoAlerta.SUSPENSAO;
        }

        public String chave() {
            return "SUSPENSAO:" + atletaId + ":" + fatoId;
        }

        public String titulo() {
            return atleta + " está suspenso";
        }

        public String mensagem() {
            return "Cumpre " + jogos + (jogos == 1 ? " jogo" : " jogos") + " de suspensão em " + competicao + ".";
        }
    }

    /** Nova lesão registrada. Só o status: "indisponível". */
    record LesaoRegistrada(UUID clubeId, UUID atletaId, String atleta, LocalDate previsaoRetorno, UUID fatoId)
            implements Fato {
        public TipoAlerta tipo() {
            return TipoAlerta.LESAO;
        }

        public String chave() {
            return "LESAO:" + atletaId + ":" + fatoId;
        }

        public String titulo() {
            return atleta + " está indisponível";
        }

        public String mensagem() {
            return previsao(previsaoRetorno);
        }
    }

    /** Lesão em retorno ou liberada. */
    record RetornoDeLesao(
            UUID clubeId, UUID atletaId, String atleta, boolean liberado, LocalDate previsaoRetorno, UUID fatoId)
            implements Fato {
        public TipoAlerta tipo() {
            return TipoAlerta.RETORNO;
        }

        public String chave() {
            return "RETORNO:" + atletaId + ":" + fatoId + ":" + (liberado ? "LIBERADO" : "EM_RETORNO");
        }

        public String titulo() {
            return liberado ? atleta + " foi liberado" : atleta + " está em retorno";
        }

        public String mensagem() {
            return liberado ? "Já pode ser relacionado para os jogos." : previsao(previsaoRetorno);
        }
    }

    /**
     * O atleta subiu para um nível de fadiga que avisa (alta, ou média se o clube configurar). A
     * mensagem é o motivo das regras, como na tela. {@code fatoId}: a mudança de nível que causou.
     */
    record FadigaElevada(UUID clubeId, UUID atletaId, String atleta, boolean alta, List<String> motivos, UUID fatoId)
            implements Fato {
        public FadigaElevada {
            motivos = List.copyOf(motivos);
        }

        public TipoAlerta tipo() {
            return TipoAlerta.FADIGA;
        }

        public String chave() {
            return "FADIGA:" + atletaId + ":" + fatoId;
        }

        public String titulo() {
            return cortar(atleta + " está com fadiga " + (alta ? "alta" : "média"), TITULO_MAXIMO);
        }

        public String mensagem() {
            String motivo = motivos.isEmpty() ? "Limite de fadiga atingido" : String.join("; ", motivos);
            return cortar(motivo + ".", MENSAGEM_MAXIMA);
        }
    }

    /**
     * Coletas seguidas da fonte falharam (cada uma depois de todas as novas tentativas). Um alerta por
     * sequência: {@code primeiraFalha} é a coleta que abriu a sequência, que só fecha quando uma
     * coleta da fonte dá certo.
     */
    record FalhaDeColeta(UUID clubeId, UUID fonteId, String fonte, int falhas, String ultimoErro, UUID primeiraFalha)
            implements Fato {
        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.FALHA_DE_COLETA;
        }

        public String chave() {
            return "FALHA_DE_COLETA:" + fonteId + ":" + primeiraFalha;
        }

        public String titulo() {
            return cortar("A coleta da fonte " + fonte + " está falhando", TITULO_MAXIMO);
        }

        public String mensagem() {
            String quantas = falhas == 1 ? "A última coleta falhou" : falhas + " coletas seguidas falharam";
            String erro = ultimoErro == null || ultimoErro.isBlank() ? "" : " Último erro: " + ultimoErro + ".";
            return cortar(
                    quantas + " depois de todas as tentativas." + erro
                            + " Novas falhas desta fonte não geram outro alerta até uma coleta dar certo.",
                    MENSAGEM_MAXIMA);
        }
    }

    /**
     * O mesmo dado da partida veio diferente de duas fontes (ou de uma fonte e da tabela oficial). O
     * mesmo conflito (partida, dado e valores) nunca gera dois alertas.
     *
     * @param valores "Fonte: valor", um por fonte
     */
    record FontesEmConflito(UUID clubeId, UUID partidaId, String partida, String dado, List<String> valores)
            implements Fato {
        public FontesEmConflito {
            valores = List.copyOf(valores);
        }

        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.FONTES_EM_CONFLITO;
        }

        public String chave() {
            String conteudo =
                    dado + "|" + String.join("|", valores.stream().sorted().toList());
            return "CONFLITO:" + partidaId + ":"
                    + UUID.nameUUIDFromBytes(conteudo.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        public String titulo() {
            return cortar("Fontes em conflito: " + dado, TITULO_MAXIMO);
        }

        public String mensagem() {
            String onde = partida == null || partida.isBlank() ? "" : partida + ". ";
            return cortar(onde + String.join("; ", valores) + ". Confira antes de usar o dado.", MENSAGEM_MAXIMA);
        }
    }

    /**
     * A tabela calculada não bate com a classificação oficial de uma fonte (T015). Mesmo tipo de alerta do
     * conflito entre fontes. {@code divergencia}: identifica o conjunto de diferenças, para a mesma
     * divergência nunca gerar dois alertas.
     *
     * @param diferencas uma descrição por time, na ordem da tabela oficial
     */
    record TabelaDivergente(
            UUID clubeId,
            UUID competicaoId,
            String competicao,
            String fonte,
            List<String> diferencas,
            String divergencia)
            implements Fato {

        /** Times citados na mensagem; o resto vira "e mais N". */
        static final int TIMES_NA_MENSAGEM = 5;

        public TabelaDivergente {
            diferencas = List.copyOf(diferencas);
        }

        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.FONTES_EM_CONFLITO;
        }

        public String chave() {
            return "TABELA:" + competicaoId + ":" + divergencia;
        }

        public String titulo() {
            return cortar("Fontes em conflito: classificação de " + competicao, TITULO_MAXIMO);
        }

        public String mensagem() {
            int resto = diferencas.size() - TIMES_NA_MENSAGEM;
            String lista = String.join("; ", diferencas.subList(0, Math.min(TIMES_NA_MENSAGEM, diferencas.size())))
                    + (resto > 0 ? "; e mais " + resto + (resto == 1 ? " time" : " times") : "");
            return cortar(
                    "A tabela calculada difere da oficial (" + fonte + "): " + lista
                            + ". Confira os resultados que faltam ou estão diferentes.",
                    MENSAGEM_MAXIMA);
        }
    }

    /**
     * Fontes dizem coisas opostas sobre um fato verificado (T023): disponibilidade de atleta, placar,
     * cartão. Sem trecho de texto nem motivo clínico.
     */
    record FatosEmConflito(UUID clubeId, String assunto, String dado, List<String> valores) implements Fato {

        public FatosEmConflito {
            valores = List.copyOf(valores);
        }

        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.FONTES_EM_CONFLITO;
        }

        public String chave() {
            String conteudo = String.join("|", valores.stream().sorted().toList());
            return "FATO:" + UUID.nameUUIDFromBytes(assunto.getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ":"
                    + UUID.nameUUIDFromBytes(conteudo.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        public String titulo() {
            return cortar("Fontes em conflito: " + dado, TITULO_MAXIMO);
        }

        public String mensagem() {
            return cortar(
                    String.join("; ", valores) + ". Confira em Fatos verificados antes de usar o dado.",
                    MENSAGEM_MAXIMA);
        }
    }

    /**
     * O relatório automático do próximo adversário ficou pronto (T026): resumo e link do relatório
     * completo. Uma vez por relatório.
     *
     * @param partida "Mandante x Visitante · dd/MM/yyyy HH:mm"
     */
    record RelatorioPronto(
            UUID clubeId, UUID relatorioId, UUID partidaId, String adversario, String partida, String resumo)
            implements Fato {
        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.RELATORIO_PRONTO;
        }

        public String chave() {
            return "RELATORIO:" + relatorioId;
        }

        public String titulo() {
            return cortar("Relatório do adversário pronto: " + adversario, TITULO_MAXIMO);
        }

        public String mensagem() {
            return cortar(partida + ". " + resumo, MENSAGEM_MAXIMA);
        }

        @Override
        public String link() {
            return linkDoRelatorio(partidaId, relatorioId);
        }
    }

    /**
     * Revisão do relatório antes do jogo (T026) com o que mudou desde a versão anterior.
     *
     * @param mudancas uma frase por mudança, na ordem das seções
     */
    record RelatorioAtualizado(
            UUID clubeId,
            UUID relatorioId,
            UUID partidaId,
            String adversario,
            String partida,
            int versao,
            List<String> mudancas)
            implements Fato {

        /** Mudanças citadas na mensagem; o resto vira "e mais N". */
        static final int MUDANCAS_NA_MENSAGEM = 5;

        public RelatorioAtualizado {
            mudancas = List.copyOf(mudancas);
        }

        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.RELATORIO_ATUALIZADO;
        }

        public String chave() {
            return "RELATORIO:" + relatorioId;
        }

        public String titulo() {
            return cortar("Relatório atualizado: " + adversario + " (versão " + versao + ")", TITULO_MAXIMO);
        }

        public String mensagem() {
            if (mudancas.isEmpty()) {
                return cortar(partida + ". Nada mudou desde a versão anterior.", MENSAGEM_MAXIMA);
            }
            int resto = mudancas.size() - MUDANCAS_NA_MENSAGEM;
            String lista = String.join("; ", mudancas.subList(0, Math.min(MUDANCAS_NA_MENSAGEM, mudancas.size())))
                    + (resto > 0 ? "; e mais " + resto + (resto == 1 ? " mudança" : " mudanças") : "");
            return cortar(partida + ". O que mudou: " + lista + ".", MENSAGEM_MAXIMA);
        }

        @Override
        public String link() {
            return linkDoRelatorio(partidaId, relatorioId);
        }
    }

    /**
     * Uma etapa do relatório automático não andou (T026): falha na geração, ou não há próximo jogo
     * cadastrado. Para o analista. {@code motivo} separa as pendências do mesmo ciclo na deduplicação.
     */
    record PendenciaNoRelatorioAutomatico(UUID clubeId, UUID cicloId, String motivo, String titulo, String mensagem)
            implements Fato {
        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.RELATORIO_AUTOMATICO;
        }

        public String chave() {
            return "AUTOMATICO:" + cicloId + ":" + motivo;
        }

        @Override
        public String titulo() {
            return cortar(titulo, TITULO_MAXIMO);
        }

        @Override
        public String mensagem() {
            return cortar(mensagem, MENSAGEM_MAXIMA);
        }
    }

    /**
     * A escalação provável do próximo adversário mudou (T029). Só nomes e formação: o motivo de alguém sair
     * fica na tela, com a fonte. A versão da partida na chave impede o alerta repetido.
     */
    record EscalacaoDoAdversarioMudou(
            UUID clubeId,
            UUID partidaId,
            int versao,
            String adversario,
            String partida,
            List<String> entraram,
            List<String> sairam,
            String formacaoAntes,
            String formacaoAgora)
            implements Fato {

        public EscalacaoDoAdversarioMudou {
            entraram = List.copyOf(entraram);
            sairam = List.copyOf(sairam);
        }

        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.ESCALACAO;
        }

        public String chave() {
            return "ESCALACAO:" + partidaId + ":" + versao;
        }

        public String titulo() {
            return cortar("Escalação provável mudou: " + adversario, TITULO_MAXIMO);
        }

        public String mensagem() {
            List<String> partes = new java.util.ArrayList<>();
            if (!entraram.isEmpty()) {
                partes.add("Entra: " + String.join(", ", entraram) + ".");
            }
            if (!sairam.isEmpty()) {
                partes.add("Sai: " + String.join(", ", sairam) + ".");
            }
            if (formacaoAgora != null) {
                partes.add("Formação: de " + formacaoAntes + " para " + formacaoAgora + ".");
            }
            return cortar(partida + ". " + String.join(" ", partes), MENSAGEM_MAXIMA);
        }

        @Override
        public String link() {
            return "/tatica?partida=" + partidaId + "&lado=adversario";
        }
    }

    /**
     * O limite diário de mensagens do WhatsApp está perto ou acabou (T031). Uma vez por dia em cada caso.
     *
     * @param dia no fuso dos clubes
     */
    record LimiteDoWhatsapp(UUID clubeId, LocalDate dia, boolean atingido, int usadas, int limite) implements Fato {
        public UUID atletaId() {
            return null;
        }

        public TipoAlerta tipo() {
            return TipoAlerta.LIMITE_WHATSAPP;
        }

        public String chave() {
            return "WHATSAPP:" + dia + ":" + (atingido ? "ATINGIDO" : "PERTO");
        }

        public String titulo() {
            return atingido
                    ? "O limite de mensagens do WhatsApp acabou hoje"
                    : "O limite de mensagens do WhatsApp está perto do fim";
        }

        public String mensagem() {
            return "Hoje (" + DATA.format(dia) + ") foram " + usadas + " de " + limite + " mensagens. "
                    + (atingido
                            ? "Até amanhã, os alertas aparecem só no painel e no e-mail de cada um."
                            : "Quando acabar, os alertas param de sair por WhatsApp até o dia seguinte.");
        }
    }

    private static String linkDoRelatorio(UUID partidaId, UUID relatorioId) {
        return "/calendario/partidas/" + partidaId + "/relatorio?versao=" + relatorioId;
    }
}
