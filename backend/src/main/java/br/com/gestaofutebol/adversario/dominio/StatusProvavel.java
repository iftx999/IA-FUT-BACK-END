package br.com.gestaofutebol.adversario.dominio;

/** Situação do jogador na escalação provável. INCERTO: fontes em conflito ou informação que pode ter vencido. */
public enum StatusProvavel {
    LESIONADO,
    SUSPENSO,
    PENDURADO,
    INCERTO,
    DISPONIVEL;

    boolean fora() {
        return this == LESIONADO || this == SUSPENSO;
    }
}
