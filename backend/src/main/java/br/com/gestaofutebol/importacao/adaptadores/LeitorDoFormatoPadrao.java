package br.com.gestaofutebol.importacao.adaptadores;

import br.com.gestaofutebol.importacao.aplicacao.PropriedadesDaImportacao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados;
import br.com.gestaofutebol.importacao.dominio.DadosInvalidosException;
import br.com.gestaofutebol.importacao.dominio.LeitorDeDados;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Conteúdo que já vem no formato padrão (JSON de {@link DadosImportados}), para os conectores de
 * {@code gf.importacao.conectores-formato-padrao}. O conector de uma API externa tem o próprio leitor.
 */
@Component
class LeitorDoFormatoPadrao implements LeitorDeDados {

    private final JsonMapper json;
    private final Set<String> conectores;

    LeitorDoFormatoPadrao(JsonMapper json, PropriedadesDaImportacao propriedades) {
        this.json = json;
        this.conectores = Set.copyOf(propriedades.conectoresFormatoPadrao());
    }

    @Override
    public Set<String> conectores() {
        return conectores;
    }

    @Override
    public DadosImportados ler(byte[] conteudo) {
        try {
            DadosImportados dados = json.readValue(conteudo, DadosImportados.class);
            if (dados == null) {
                throw new DadosInvalidosException("conteúdo vazio");
            }
            return dados;
        } catch (JacksonException e) {
            for (Throwable c = e; c != null; c = c.getCause()) {
                if (c instanceof DadosInvalidosException invalidos) {
                    throw invalidos;
                }
            }
            throw new DadosInvalidosException(descrever(e), e);
        }
    }

    /** Diz ao analista qual campo falhou ("partidas[0].rodada"), sem o jargão da biblioteca. */
    private static String descrever(JacksonException e) {
        if (e instanceof DatabindException d && !d.getPath().isEmpty()) {
            StringBuilder campo = new StringBuilder();
            for (var ref : d.getPath()) {
                if (ref.getIndex() >= 0) {
                    campo.append('[').append(ref.getIndex()).append(']');
                } else if (ref.getPropertyName() != null) {
                    campo.append(campo.isEmpty() ? "" : ".").append(ref.getPropertyName());
                }
            }
            return "campo ausente ou inválido: " + campo;
        }
        return "não é um JSON no formato padrão";
    }
}
