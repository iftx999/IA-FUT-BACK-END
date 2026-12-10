package br.com.gestaofutebol.fadiga.aplicacao;

import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.RegraDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.TipoDeRegra;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param sugestao regras usadas pelo clube que ainda não salvou as próprias. Valores a validar com a
 *     preparação física (ADR 0009)
 * @param distanciaMaximaDias distância máxima entre hoje e a data avaliada
 */
@ConfigurationProperties("gf.fadiga")
public record PropriedadesDaFadiga(List<Sugerida> sugestao, int distanciaMaximaDias) {

    public record Sugerida(
            TipoDeRegra tipo, Integer janelaDias, BigDecimal limite, NivelDeFadiga nivel, boolean ativa) {}

    public PropriedadesDaFadiga {
        sugestao = sugestao == null ? List.of() : List.copyOf(sugestao);
    }

    /** Falha na subida se a sugestão do arquivo de configuração for inválida. */
    public List<RegraDeFadiga> regrasSugeridas() {
        return sugestao.stream()
                .map(s -> new RegraDeFadiga(s.tipo(), s.janelaDias(), s.limite(), s.nivel(), s.ativa()))
                .toList();
    }
}
