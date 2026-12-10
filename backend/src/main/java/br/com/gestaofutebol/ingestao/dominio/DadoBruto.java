package br.com.gestaofutebol.ingestao.dominio;

import java.util.Arrays;
import java.util.Objects;

/** Resposta da fonte como veio (JSON, XML, HTML, RSS). Guardada sempre, antes de qualquer leitura. */
public record DadoBruto(byte[] conteudo, String tipoDeConteudo, String urlDeOrigem) {

    public DadoBruto {
        Objects.requireNonNull(conteudo, "conteudo");
        conteudo = conteudo.clone();
        if (tipoDeConteudo == null || tipoDeConteudo.isBlank()) {
            tipoDeConteudo = "application/octet-stream";
        }
    }

    @Override
    public byte[] conteudo() {
        return conteudo.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DadoBruto d
                && Arrays.equals(conteudo, d.conteudo)
                && tipoDeConteudo.equals(d.tipoDeConteudo)
                && Objects.equals(urlDeOrigem, d.urlDeOrigem);
    }

    @Override
    public int hashCode() {
        return Objects.hash(Arrays.hashCode(conteudo), tipoDeConteudo, urlDeOrigem);
    }

    @Override
    public String toString() {
        return "DadoBruto[" + conteudo.length + " bytes, " + tipoDeConteudo + ", " + urlDeOrigem + "]";
    }
}
