package br.com.gestaofutebol.ingestao.dominio;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.EnumSet;
import java.util.Set;

/**
 * Quem pode adicionar fonte ao catálogo do clube (T020, ADR 0012). A decisão é do clube; o padrão é
 * {@link #GESTOR_E_ANALISTA}. O GESTOR sempre pode.
 */
public enum QuemAdicionaFontes {
    SO_GESTOR(EnumSet.of(Perfil.GESTOR)),
    GESTOR_E_ANALISTA(EnumSet.of(Perfil.GESTOR, Perfil.ANALISTA)),
    TODOS(EnumSet.allOf(Perfil.class));

    public static final QuemAdicionaFontes PADRAO = GESTOR_E_ANALISTA;

    private final Set<Perfil> perfis;

    QuemAdicionaFontes(Set<Perfil> perfis) {
        this.perfis = perfis;
    }

    public boolean permite(Perfil perfil) {
        return perfil != null && perfis.contains(perfil);
    }
}
