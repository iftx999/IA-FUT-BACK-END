package br.com.gestaofutebol.fadiga.dominio;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Regras de fadiga do clube. {@code sugerida} quando o clube ainda não salvou a própria configuração e
 * vale a sugestão do sistema, que precisa ser revisada pela preparação física.
 */
public record ConfiguracaoDeFadiga(
        List<RegraDeFadiga> regras, boolean sugerida, Instant atualizadaEm, UUID atualizadaPor) {

    public static final int MAXIMO_DE_REGRAS = 20;

    public ConfiguracaoDeFadiga {
        regras = List.copyOf(Objects.requireNonNull(regras, "regras"));
        if (regras.size() > MAXIMO_DE_REGRAS) {
            throw new IllegalArgumentException("no máximo " + MAXIMO_DE_REGRAS + " regras");
        }
        record Chave(TipoDeRegra tipo, Integer janela, java.math.BigDecimal limite) {}
        var vistas = new HashSet<Chave>();
        for (RegraDeFadiga r : regras) {
            var chave = new Chave(
                    r.tipo(),
                    r.janelaDias(),
                    r.limite() == null ? null : r.limite().stripTrailingZeros());
            if (!vistas.add(chave)) {
                throw new IllegalArgumentException("há duas regras iguais (mesmo tipo, janela e limite)");
            }
        }
    }

    public static ConfiguracaoDeFadiga sugerida(List<RegraDeFadiga> regras) {
        return new ConfiguracaoDeFadiga(regras, true, null, null);
    }

    public List<RegraDeFadiga> ativas() {
        return regras.stream().filter(RegraDeFadiga::ativa).toList();
    }
}
