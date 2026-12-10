package br.com.gestaofutebol.adversario.dominio;

/** Seções do relatório do adversário (T025, docs/04-ia-adversario.md), na ordem em que aparecem. */
public enum SecaoDoRelatorio {
    CARTOES("Cartões"),
    LESOES("Lesões"),
    ESCALACAO("Possíveis escalações"),
    COMO_JOGA("Como joga"),
    BOLA_PARADA("Bola parada"),
    CRUZAMENTO("Cruzamento com o seu time");

    private final String titulo;

    SecaoDoRelatorio(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }
}
