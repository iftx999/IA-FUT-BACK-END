package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.util.Collection;
import java.util.Comparator;

/** Ordem dos selos: confirmado oficial, imprensa, não confirmado. Afirmação vale pelo selo mais fraco. */
public final class Selos {

    private static final Comparator<SeloDoRelatorio> FORCA = Comparator.comparingInt(Selos::forca);

    private Selos() {}

    /** O mais fraco; sem selo nenhum, não confirmado. */
    public static SeloDoRelatorio maisFraco(Collection<SeloDoRelatorio> selos) {
        return selos.stream().min(FORCA).orElse(SeloDoRelatorio.NAO_CONFIRMADO);
    }

    /** O mais forte; sem selo nenhum, não confirmado. */
    public static SeloDoRelatorio maisForte(Collection<SeloDoRelatorio> selos) {
        return selos.stream().max(FORCA).orElse(SeloDoRelatorio.NAO_CONFIRMADO);
    }

    private static int forca(SeloDoRelatorio s) {
        return switch (s) {
            case CONFIRMADO_OFICIAL -> 2;
            case IMPRENSA -> 1;
            case NAO_CONFIRMADO -> 0;
        };
    }
}
