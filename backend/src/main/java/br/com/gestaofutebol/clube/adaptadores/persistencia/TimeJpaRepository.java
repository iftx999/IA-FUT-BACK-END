package br.com.gestaofutebol.clube.adaptadores.persistencia;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TimeJpaRepository extends JpaRepository<TimeEntidade, UUID> {

    @Query("select t from TimeEntidade t where t.nomeBusca like :padrao escape '\\' order by t.nomeBusca, t.id")
    Page<TimeEntidade> buscar(@Param("padrao") String padrao, Pageable pagina);

    boolean existsByNomeBusca(String nomeBusca);
}
