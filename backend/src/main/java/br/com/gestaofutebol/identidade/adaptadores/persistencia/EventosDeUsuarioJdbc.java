package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario;
import br.com.gestaofutebol.identidade.dominio.EventosDeUsuario;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class EventosDeUsuarioJdbc implements EventosDeUsuario {

    private final JdbcTemplate jdbc;

    EventosDeUsuarioJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void registrar(EventoDeUsuario e) {
        jdbc.update(
                """
                insert into evento_de_usuario
                    (id, clube_id, usuario_id, autor_id, tipo, perfil_antes, perfil_depois, ocorrido_em)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                e.id(),
                e.clubeId(),
                e.usuarioId(),
                e.autorId(),
                e.tipo().name(),
                e.perfilAntes() == null ? null : e.perfilAntes().name(),
                e.perfilDepois() == null ? null : e.perfilDepois().name(),
                Timestamp.from(e.ocorridoEm()));
    }

    @Override
    public List<EventoDeUsuario> doUsuario(UUID clubeId, UUID usuarioId, int maximo) {
        return jdbc.query(
                """
                select * from evento_de_usuario where clube_id = ? and usuario_id = ?
                order by ocorrido_em desc, id limit ?
                """,
                (rs, linha) -> new EventoDeUsuario(
                        rs.getObject("id", UUID.class),
                        rs.getObject("clube_id", UUID.class),
                        rs.getObject("usuario_id", UUID.class),
                        rs.getObject("autor_id", UUID.class),
                        EventoDeUsuario.Tipo.valueOf(rs.getString("tipo")),
                        perfil(rs.getString("perfil_antes")),
                        perfil(rs.getString("perfil_depois")),
                        rs.getTimestamp("ocorrido_em").toInstant()),
                clubeId,
                usuarioId,
                maximo);
    }

    private static Perfil perfil(String nome) {
        return nome == null ? null : Perfil.valueOf(nome);
    }
}
