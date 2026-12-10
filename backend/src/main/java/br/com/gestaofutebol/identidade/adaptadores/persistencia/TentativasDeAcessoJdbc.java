package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.identidade.dominio.TentativasDeAcesso;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class TentativasDeAcessoJdbc implements TentativasDeAcesso {

    private final JdbcClient jdbc;

    TentativasDeAcessoJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void registrar(Tipo tipo, String chave, Instant quando) {
        jdbc.sql("insert into tentativa_de_acesso (id, tipo, chave, ocorrida_em) values (:id, :tipo, :chave, :quando)")
                .param("id", UUID.randomUUID())
                .param("tipo", tipo.name())
                .param("chave", chave)
                .param("quando", Timestamp.from(quando))
                .update();
    }

    @Override
    public List<Instant> recentes(Tipo tipo, String chave, Instant desde, int maximo) {
        return jdbc.sql("""
                        select ocorrida_em from tentativa_de_acesso
                        where tipo = :tipo and chave = :chave and ocorrida_em > :desde
                        order by ocorrida_em desc limit :maximo
                        """)
                .param("tipo", tipo.name())
                .param("chave", chave)
                .param("desde", Timestamp.from(desde))
                .param("maximo", maximo)
                .query((rs, linha) -> rs.getTimestamp(1).toInstant())
                .list();
    }

    @Override
    public void esquecer(Tipo tipo, String chave) {
        jdbc.sql("delete from tentativa_de_acesso where tipo = :tipo and chave = :chave")
                .param("tipo", tipo.name())
                .param("chave", chave)
                .update();
    }

    @Override
    public int apagarAntigas(Instant antesDe) {
        return jdbc.sql("delete from tentativa_de_acesso where ocorrida_em < :antes")
                .param("antes", Timestamp.from(antesDe))
                .update();
    }
}
