package br.com.gestaofutebol.clube.dominio;

import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Escudo do clube (imagem). Só PNG, JPEG e WebP, reconhecidos pelos primeiros bytes do arquivo e não
 * pelo nome ou pelo tipo declarado. SVG fica de fora porque pode carregar script.
 */
public record Escudo(UUID clubeId, byte[] conteudo, TipoDeImagem tipo, Instant atualizadoEm) {

    public enum TipoDeImagem {
        PNG("image/png"),
        JPEG("image/jpeg"),
        WEBP("image/webp");

        private final String mime;

        TipoDeImagem(String mime) {
            this.mime = mime;
        }

        public String mime() {
            return mime;
        }

        /** Tipo pela assinatura do arquivo. */
        public static Optional<TipoDeImagem> detectar(byte[] b) {
            if (b.length >= 8
                    && (b[0] & 0xFF) == 0x89
                    && b[1] == 'P'
                    && b[2] == 'N'
                    && b[3] == 'G'
                    && b[4] == 0x0D
                    && b[5] == 0x0A
                    && b[6] == 0x1A
                    && b[7] == 0x0A) {
                return Optional.of(PNG);
            }
            if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
                return Optional.of(JPEG);
            }
            if (b.length >= 12
                    && b[0] == 'R'
                    && b[1] == 'I'
                    && b[2] == 'F'
                    && b[3] == 'F'
                    && b[8] == 'W'
                    && b[9] == 'E'
                    && b[10] == 'B'
                    && b[11] == 'P') {
                return Optional.of(WEBP);
            }
            return Optional.empty();
        }
    }

    public Escudo {
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(conteudo, "conteudo");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(atualizadoEm, "atualizadoEm");
        conteudo = conteudo.clone();
    }

    /**
     * Valida e monta o escudo enviado.
     *
     * @param tamanhoMaximo em bytes (configuração)
     */
    public static Escudo enviado(UUID clubeId, byte[] conteudo, long tamanhoMaximo, Instant agora) {
        if (conteudo == null || conteudo.length == 0) {
            throw new IllegalArgumentException("envie uma imagem para o escudo");
        }
        if (conteudo.length > tamanhoMaximo) {
            throw new IllegalArgumentException(
                    "o escudo pode ter até " + (tamanhoMaximo / 1024) + " KB; reduza a imagem e tente de novo");
        }
        TipoDeImagem tipo = TipoDeImagem.detectar(conteudo)
                .orElseThrow(() -> new IllegalArgumentException("o escudo precisa ser uma imagem PNG, JPEG ou WebP"));
        return new Escudo(clubeId, conteudo, tipo, agora);
    }

    @Override
    public byte[] conteudo() {
        return conteudo.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Escudo e
                && clubeId.equals(e.clubeId)
                && Arrays.equals(conteudo, e.conteudo)
                && tipo == e.tipo
                && atualizadoEm.equals(e.atualizadoEm);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clubeId, Arrays.hashCode(conteudo), tipo, atualizadoEm);
    }

    @Override
    public String toString() {
        return "Escudo[" + tipo + ", " + conteudo.length + " bytes]";
    }
}
