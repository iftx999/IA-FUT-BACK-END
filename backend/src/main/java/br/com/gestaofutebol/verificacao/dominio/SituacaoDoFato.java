package br.com.gestaofutebol.verificacao.dominio;

/** Como o fato está diante das outras fontes sobre o mesmo assunto (T023). */
public enum SituacaoDoFato {
    /** Vale: nenhuma fonte diz o contrário (ou quem diz o contrário foi contestado pela oficial). */
    VIGENTE,
    /** Fontes não oficiais (ou duas oficiais) dizem coisas opostas: o analista decide. */
    EM_CONFLITO,
    /** Diz o contrário do que uma fonte oficial afirma. */
    CONTESTADO,
    /** Um fato mais recente sobre o mesmo assunto tomou o lugar deste (fica no histórico). */
    SUBSTITUIDO
}
