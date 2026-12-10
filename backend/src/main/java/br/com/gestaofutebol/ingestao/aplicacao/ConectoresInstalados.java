package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Implementações de {@link ConectorDeFonte} presentes na aplicação, por código. */
@Component
public class ConectoresInstalados {

    private final Map<String, ConectorDeFonte> porCodigo;

    public ConectoresInstalados(List<ConectorDeFonte> conectores) {
        this.porCodigo =
                conectores.stream().collect(Collectors.toUnmodifiableMap(ConectorDeFonte::codigo, Function.identity()));
    }

    public Optional<ConectorDeFonte> porCodigo(String codigo) {
        return Optional.ofNullable(porCodigo.get(codigo));
    }

    public List<String> codigos() {
        return porCodigo.keySet().stream().sorted().toList();
    }
}
