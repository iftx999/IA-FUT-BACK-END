package br.com.gestaofutebol.clube.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.suporte.CaixaDeImagens;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EscudoECoresTest {

    private static final long LIMITE = 512 * 1024;
    private final UUID clube = UUID.randomUUID();

    @Test
    void aceitaPngJpegEWebpPelaAssinatura() {
        assertThat(Escudo.enviado(clube, CaixaDeImagens.PNG, LIMITE, Instant.now())
                        .tipo())
                .isEqualTo(Escudo.TipoDeImagem.PNG);
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
        assertThat(Escudo.enviado(clube, jpeg, LIMITE, Instant.now()).tipo()).isEqualTo(Escudo.TipoDeImagem.JPEG);
        byte[] webp = "RIFF\0\0\0\0WEBPVP8 ".getBytes();
        assertThat(Escudo.enviado(clube, webp, LIMITE, Instant.now()).tipo()).isEqualTo(Escudo.TipoDeImagem.WEBP);
    }

    @Test
    void recusaTipoInvalidoVazioOuGrandeDemais() {
        assertThatThrownBy(() -> Escudo.enviado(clube, CaixaDeImagens.GIF, LIMITE, Instant.now()))
                .hasMessageContaining("PNG, JPEG ou WebP");
        assertThatThrownBy(() -> Escudo.enviado(clube, CaixaDeImagens.SVG, LIMITE, Instant.now()))
                .hasMessageContaining("PNG, JPEG ou WebP");
        assertThatThrownBy(() -> Escudo.enviado(clube, new byte[0], LIMITE, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        Escudo.enviado(clube, CaixaDeImagens.pngDeTamanho((int) LIMITE + 1), LIMITE, Instant.now()))
                .hasMessageContaining("512 KB");
        assertThat(Escudo.enviado(clube, CaixaDeImagens.pngDeTamanho((int) LIMITE), LIMITE, Instant.now()))
                .isNotNull();
    }

    @Test
    void corNoFormatoHex() {
        assertThat(new CorHex(" #1b5e20 ").valor()).isEqualTo("#1B5E20");
        assertThat(CorHex.opcional("  ")).isNull();
        assertThatThrownBy(() -> new CorHex("verde")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CorHex("#FFF")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void secundariaPedePrimaria() {
        Clube c = new Clube(clube, UUID.randomUUID(), "Clube", Serie.A);
        assertThatThrownBy(() -> c.comCores(null, new CorHex("#FFFFFF"))).isInstanceOf(IllegalArgumentException.class);
        Clube colorido = c.comCores(new CorHex("#C62828"), null);
        assertThat(colorido.corPrimaria().valor()).isEqualTo("#C62828");
        assertThat(colorido.comDadosBasicos("Outro", Serie.B).corPrimaria()).isEqualTo(colorido.corPrimaria());
    }
}
