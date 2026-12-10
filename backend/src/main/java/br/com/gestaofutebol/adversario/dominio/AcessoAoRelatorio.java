package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Quem lê o relatório do adversário no clube (T028). GESTOR, COMISSAO_TECNICA e ANALISTA leem sempre (o
 * analista opera as fontes e gera o relatório). Os demais perfis só se o clube liberar. Sem regra salva,
 * vale o padrão: ninguém além dos três.
 */
public record AcessoAoRelatorio(Set<Perfil> perfisLiberados) {

    public static final Set<Perfil> SEMPRE = EnumSet.of(Perfil.GESTOR, Perfil.COMISSAO_TECNICA, Perfil.ANALISTA);
    public static final Set<Perfil> LIBERAVEIS = EnumSet.complementOf(EnumSet.copyOf(SEMPRE));
    public static final AcessoAoRelatorio PADRAO = new AcessoAoRelatorio(Set.of());

    public AcessoAoRelatorio {
        Objects.requireNonNull(perfisLiberados, "perfisLiberados");
        if (!LIBERAVEIS.containsAll(perfisLiberados)) {
            throw new IllegalArgumentException("só dá para liberar " + LIBERAVEIS + ": os demais já leem o relatório");
        }
        perfisLiberados = perfisLiberados.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(perfisLiberados));
    }

    public boolean permite(Perfil perfil) {
        return SEMPRE.contains(perfil) || perfisLiberados.contains(perfil);
    }
}
