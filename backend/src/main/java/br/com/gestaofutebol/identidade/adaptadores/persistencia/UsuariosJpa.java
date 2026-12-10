package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.identidade.dominio.Usuarios;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class UsuariosJpa implements Usuarios {

    private final UsuarioJpaRepository repositorio;
    private final JdbcTemplate jdbc;

    UsuariosJpa(UsuarioJpaRepository repositorio, JdbcTemplate jdbc) {
        this.repositorio = repositorio;
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Usuario> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(UsuarioEntidade::paraDominio);
    }

    @Override
    public List<Usuario> ativosComPerfis(UUID clubeId, Collection<Perfil> perfis) {
        if (perfis.isEmpty()) {
            return List.of();
        }
        return repositorio.findByClubeIdAndAtivoTrueAndPerfilIn(clubeId, perfis).stream()
                .map(UsuarioEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Usuario> porIds(UUID clubeId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return repositorio.findByClubeIdAndIdIn(clubeId, ids).stream()
                .map(UsuarioEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Usuario> gestoresAtivosComTrava(UUID clubeId) {
        return repositorio.findByClubeIdAndAtivoTrueAndPerfilOrderById(clubeId, Perfil.GESTOR).stream()
                .map(UsuarioEntidade::paraDominio)
                .toList();
    }

    @Override
    public Pagina<Usuario> listar(UUID clubeId, PedidoPagina pedido) {
        Page<UsuarioEntidade> pagina = repositorio.findAllByClubeId(
                clubeId, PageRequest.of(pedido.pagina(), pedido.tamanho(), Sort.by("nome", "id")));
        return new Pagina<>(
                pagina.map(UsuarioEntidade::paraDominio).getContent(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }

    @Override
    public Usuario salvar(Usuario usuario) {
        UsuarioEntidade entidade = repositorio
                .findByIdAndClubeId(usuario.id(), usuario.clubeId())
                .map(existente -> {
                    existente.copiar(usuario);
                    return existente;
                })
                .orElseGet(() -> UsuarioEntidade.de(usuario));
        // Grava já: o link e a trilha, por JDBC na mesma transação, apontam para esta linha.
        return repositorio.saveAndFlush(entidade).paraDominio();
    }

    @Override
    public Optional<Usuario> paraAutenticacaoPorEmail(String email) {
        return jdbc.query("select * from autenticacao_usuario_por_email(?)", UsuariosJpa::mapear, email).stream()
                .findFirst();
    }

    @Override
    public Optional<Usuario> paraAutenticacaoPorId(UUID id) {
        return jdbc.query("select * from autenticacao_usuario_por_id(?)", UsuariosJpa::mapear, id).stream()
                .findFirst();
    }

    private static Usuario mapear(ResultSet rs, int linha) throws SQLException {
        return new Usuario(
                rs.getObject("id", UUID.class),
                rs.getObject("clube_id", UUID.class),
                rs.getString("nome"),
                rs.getString("email"),
                rs.getString("senha_hash"),
                Perfil.valueOf(rs.getString("perfil")),
                rs.getBoolean("ativo"),
                rs.getBoolean("convite_pendente"),
                rs.getTimestamp("senha_definida_em") == null
                        ? null
                        : rs.getTimestamp("senha_definida_em").toInstant());
    }
}
