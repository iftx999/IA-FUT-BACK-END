package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import br.com.gestaofutebol.alertas.dominio.HorarioSilencioso;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDeNotificacao;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDoUsuario;
import br.com.gestaofutebol.alertas.dominio.PreferenciasDoUsuario.Canais;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import java.sql.Time;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Preferências em SQL direto: duas tabelas pequenas, sem ciclo de vida de entidade. */
@Repository
class PreferenciasDeNotificacaoJdbc implements PreferenciasDeNotificacao {

    private final NamedParameterJdbcTemplate jdbc;

    PreferenciasDeNotificacaoJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public PreferenciasDoUsuario doUsuario(UUID clubeId, UUID usuarioId) {
        return dosUsuarios(clubeId, List.of(usuarioId)).get(usuarioId);
    }

    @Override
    public Map<UUID, PreferenciasDoUsuario> dosUsuarios(UUID clubeId, Collection<UUID> usuarioIds) {
        Map<UUID, PreferenciasDoUsuario> resultado = new HashMap<>();
        if (usuarioIds.isEmpty()) {
            return resultado;
        }
        var params = new MapSqlParameterSource("clube", clubeId).addValue("ids", usuarioIds);
        Map<UUID, Map<TipoAlerta, Canais>> canais = new HashMap<>();
        jdbc.query(
                "SELECT usuario_id, tipo, painel, email, whatsapp FROM preferencia_notificacao"
                        + " WHERE clube_id = :clube AND usuario_id IN (:ids)",
                params,
                rs -> {
                    canais.computeIfAbsent(rs.getObject("usuario_id", UUID.class), k -> new EnumMap<>(TipoAlerta.class))
                            .put(
                                    TipoAlerta.valueOf(rs.getString("tipo")),
                                    new Canais(
                                            rs.getBoolean("painel"),
                                            rs.getBoolean("email"),
                                            rs.getBoolean("whatsapp")));
                });
        Map<UUID, HorarioSilencioso> silencios = new HashMap<>();
        jdbc.query(
                "SELECT usuario_id, inicio, fim FROM horario_silencioso WHERE clube_id = :clube AND usuario_id IN (:ids)",
                params,
                rs -> {
                    silencios.put(
                            rs.getObject("usuario_id", UUID.class),
                            new HorarioSilencioso(
                                    rs.getTime("inicio").toLocalTime(),
                                    rs.getTime("fim").toLocalTime()));
                });
        for (UUID id : usuarioIds) {
            resultado.put(
                    id,
                    new PreferenciasDoUsuario(
                            id, canais.getOrDefault(id, Map.of()), Optional.ofNullable(silencios.get(id))));
        }
        return resultado;
    }

    @Override
    public void salvar(UUID clubeId, PreferenciasDoUsuario p) {
        var base = new MapSqlParameterSource("clube", clubeId).addValue("usuario", p.usuarioId());
        jdbc.update("DELETE FROM preferencia_notificacao WHERE clube_id = :clube AND usuario_id = :usuario", base);
        p.porTipo()
                .forEach((tipo, c) -> jdbc.update(
                        "INSERT INTO preferencia_notificacao (usuario_id, clube_id, tipo, painel, email, whatsapp)"
                                + " VALUES (:usuario, :clube, :tipo, :painel, :email, :whatsapp)",
                        new MapSqlParameterSource(base.getValues())
                                .addValue("tipo", tipo.name())
                                .addValue("painel", c.painel())
                                .addValue("email", c.email())
                                .addValue("whatsapp", c.whatsapp())));
        jdbc.update("DELETE FROM horario_silencioso WHERE clube_id = :clube AND usuario_id = :usuario", base);
        p.silencio()
                .ifPresent(s -> jdbc.update(
                        "INSERT INTO horario_silencioso (usuario_id, clube_id, inicio, fim) VALUES (:usuario, :clube, :inicio, :fim)",
                        new MapSqlParameterSource(base.getValues())
                                .addValue("inicio", Time.valueOf(s.inicio()))
                                .addValue("fim", Time.valueOf(s.fim()))));
    }
}
