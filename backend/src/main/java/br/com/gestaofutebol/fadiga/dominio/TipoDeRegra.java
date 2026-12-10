package br.com.gestaofutebol.fadiga.dominio;

import java.math.BigDecimal;

/**
 * Fatores de fadiga. Cada regra compara um indicador do atleta com um limite configurado pelo clube.
 *
 * <ul>
 *   <li>{@link #MINUTOS_JOGADOS}: minutos jogados na janela, dispara quando chega ao limite;
 *   <li>{@link #JOGOS_NA_JANELA}: jogos em que o atleta entrou em campo na janela;
 *   <li>{@link #INTERVALO_CURTO}: dias desde o último jogo até a data avaliada, dispara quando é
 *       <b>menor</b> que o limite (sem janela);
 *   <li>{@link #CARGA_DE_TREINO}: soma da carga de treino na janela, na unidade do clube.
 * </ul>
 */
public enum TipoDeRegra {
    MINUTOS_JOGADOS(true, true, new BigDecimal("10000")),
    JOGOS_NA_JANELA(true, true, new BigDecimal("30")),
    INTERVALO_CURTO(false, true, new BigDecimal("30")),
    CARGA_DE_TREINO(true, false, new BigDecimal("9999999.99"));

    private final boolean usaJanela;
    private final boolean limiteInteiro;
    private final BigDecimal limiteMaximo;

    TipoDeRegra(boolean usaJanela, boolean limiteInteiro, BigDecimal limiteMaximo) {
        this.usaJanela = usaJanela;
        this.limiteInteiro = limiteInteiro;
        this.limiteMaximo = limiteMaximo;
    }

    public boolean usaJanela() {
        return usaJanela;
    }

    public boolean limiteInteiro() {
        return limiteInteiro;
    }

    public BigDecimal limiteMaximo() {
        return limiteMaximo;
    }
}
