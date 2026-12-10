package br.com.gestaofutebol.carga.dominio;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CargasDeTreino {

    /** Grava; se já existe a mesma (atleta, data, sessão), substitui. */
    CargaTreino salvar(CargaTreino carga);

    void salvarTodas(Collection<CargaTreino> cargas);

    Optional<CargaTreino> porId(UUID clubeId, UUID id);

    void remover(UUID clubeId, UUID id);

    /** Sessões do clube entre as datas (inclusive), da mais recente. {@code atletaId} nulo = todos. */
    List<CargaTreino> doPeriodo(UUID clubeId, UUID atletaId, LocalDate de, LocalDate ate);
}
