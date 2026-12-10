package br.com.gestaofutebol.tatica.adaptadores.config;

import br.com.gestaofutebol.tatica.dominio.Formacao;
import br.com.gestaofutebol.tatica.dominio.Formacoes;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Formações lidas de um arquivo JSON ({@code gf.tatica.formacoes}, por padrão o
 * {@code tatica/formacoes.json} do classpath). Formação nova entra só no arquivo, sem mexer no
 * código. Arquivo inválido impede a aplicação de subir.
 */
@Component
public class FormacoesEmArquivo implements Formacoes {

    private final List<Formacao> formacoes;

    public FormacoesEmArquivo(@Value("${gf.tatica.formacoes}") Resource arquivo, JsonMapper json) {
        this.formacoes = ler(arquivo, json);
    }

    static List<Formacao> ler(Resource arquivo, JsonMapper json) {
        try (InputStream entrada = arquivo.getInputStream()) {
            List<Formacao> lidas = List.copyOf(json.readValue(entrada, new TypeReference<List<Formacao>>() {}));
            if (lidas.isEmpty()) {
                throw new IllegalStateException("nenhuma formação configurada em " + arquivo);
            }
            Set<String> codigos = new HashSet<>();
            for (Formacao f : lidas) {
                if (!codigos.add(f.codigo())) {
                    throw new IllegalStateException("formação repetida na configuração: " + f.codigo());
                }
            }
            return lidas;
        } catch (IOException e) {
            throw new UncheckedIOException("não foi possível ler as formações em " + arquivo, e);
        }
    }

    @Override
    public List<Formacao> todas() {
        return formacoes;
    }
}
