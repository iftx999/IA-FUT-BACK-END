package br.com.gestaofutebol.calendario.dominio;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Regras da tabela de uma competição (e, portanto, de uma temporada): ordem dos critérios de
 * desempate e zonas coloridas. Sem regra gravada vale a ordem padrão da configuração e nenhuma zona.
 */
public record RegrasDaClassificacao(
        UUID clubeId, UUID competicaoId, List<CriterioDeDesempate> criterios, List<ZonaDaTabela> zonas) {

    public static final int MAXIMO_DE_ZONAS = 10;

    public RegrasDaClassificacao {
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(competicaoId, "competicaoId");
        criterios = List.copyOf(Objects.requireNonNull(criterios, "criterios"));
        if (new HashSet<>(criterios).size() != criterios.size()) {
            throw new IllegalArgumentException("critério de desempate repetido");
        }
        zonas = Objects.requireNonNull(zonas, "zonas").stream()
                .sorted((a, b) -> Integer.compare(a.inicio(), b.inicio()))
                .toList();
        if (zonas.size() > MAXIMO_DE_ZONAS) {
            throw new IllegalArgumentException("no máximo " + MAXIMO_DE_ZONAS + " zonas");
        }
        for (int i = 1; i < zonas.size(); i++) {
            if (zonas.get(i).sobrepoe(zonas.get(i - 1))) {
                throw new IllegalArgumentException("as zonas "
                        + zonas.get(i - 1).nome() + " e " + zonas.get(i).nome() + " têm posições em comum");
            }
        }
    }

    public static RegrasDaClassificacao padrao(UUID clubeId, UUID competicaoId, List<CriterioDeDesempate> criterios) {
        return new RegrasDaClassificacao(clubeId, competicaoId, criterios, List.of());
    }
}
