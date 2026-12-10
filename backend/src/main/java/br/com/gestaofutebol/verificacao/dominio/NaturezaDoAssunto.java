package br.com.gestaofutebol.verificacao.dominio;

/** O tipo de assunto decide o que é "oposto" e se o fato envelhece. */
public enum NaturezaDoAssunto {
    /** Placar, cartão, pênalti: só existe um valor certo; valores diferentes se opõem. Não envelhece. */
    UNICO("partida:", "cartao:", "penalti:"),
    /** Disponível contra indisponível (lesão ou suspensão). Muda com o tempo. */
    DISPONIBILIDADE("disponibilidade:"),
    /** Provável escalação, mudança tática: versões diferentes não se opõem, só não se confirmam. */
    LIVRE("escalacao:", "tatica:");

    private final String[] prefixos;

    NaturezaDoAssunto(String... prefixos) {
        this.prefixos = prefixos;
    }

    public static NaturezaDoAssunto de(String assunto) {
        for (NaturezaDoAssunto n : values()) {
            for (String p : n.prefixos) {
                if (assunto.startsWith(p)) {
                    return n;
                }
            }
        }
        throw new IllegalArgumentException("assunto desconhecido: " + assunto);
    }

    /** O fato antigo deixa de valer quando chega um mais novo. */
    public boolean mudaComOTempo() {
        return this != UNICO;
    }

    /** Os dois sentidos não podem ser verdade ao mesmo tempo. */
    public boolean opostos(String a, String b) {
        return switch (this) {
            case UNICO -> !a.equals(b);
            case DISPONIBILIDADE -> disponivel(a) != disponivel(b);
            case LIVRE -> false;
        };
    }

    /** Lado do sentido num conflito (os sentidos de um mesmo lado não se opõem entre si). */
    public String lado(String sentido) {
        return this == DISPONIBILIDADE ? (disponivel(sentido) ? "DISPONIVEL" : "INDISPONIVEL") : sentido;
    }

    private static boolean disponivel(String sentido) {
        return AssuntoDoFato.DISPONIVEL.equals(sentido);
    }
}
