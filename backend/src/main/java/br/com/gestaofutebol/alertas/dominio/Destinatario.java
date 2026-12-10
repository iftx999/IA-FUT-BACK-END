package br.com.gestaofutebol.alertas.dominio;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.UUID;

public record Destinatario(UUID usuarioId, Perfil perfil) {}
