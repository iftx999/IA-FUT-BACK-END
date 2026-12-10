package br.com.gestaofutebol.alertas.dominio;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Canais escolhidos por tipo de alerta e horário silencioso. Sem escolha gravada: painel e e-mail. WhatsApp só
 * com escolha e consentimento (T031).
 */
public record PreferenciasDoUsuario(
        UUID usuarioId, Map<TipoAlerta, Canais> porTipo, Optional<HorarioSilencioso> silencio) {

    public record Canais(boolean painel, boolean email, boolean whatsapp) {
        public static final Canais PADRAO = new Canais(true, true);

        public Canais(boolean painel, boolean email) {
            this(painel, email, false);
        }
    }

    public PreferenciasDoUsuario {
        porTipo = Map.copyOf(porTipo);
    }

    public static PreferenciasDoUsuario padrao(UUID usuarioId) {
        return new PreferenciasDoUsuario(usuarioId, Map.of(), Optional.empty());
    }

    public Canais canais(TipoAlerta tipo) {
        return porTipo.getOrDefault(tipo, Canais.PADRAO);
    }
}
