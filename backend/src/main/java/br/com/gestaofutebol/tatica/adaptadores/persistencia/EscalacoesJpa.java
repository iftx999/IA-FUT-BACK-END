package br.com.gestaofutebol.tatica.adaptadores.persistencia;

import br.com.gestaofutebol.tatica.dominio.Escalacao;
import br.com.gestaofutebol.tatica.dominio.Escalacoes;
import br.com.gestaofutebol.tatica.dominio.Versao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class EscalacoesJpa implements Escalacoes {

    private final EscalacaoJpaRepository repositorio;

    EscalacoesJpa(EscalacaoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Escalacao> daPartida(UUID clubeId, UUID partidaId) {
        return repositorio
                .findByClubeIdAndPartidaIdAndPrincipalTrue(clubeId, partidaId)
                .map(EscalacaoEntidade::paraDominio);
    }

    @Override
    public List<Escalacao> versoes(UUID clubeId, UUID partidaId) {
        return repositorio.findByClubeIdAndPartidaIdOrderByVersao(clubeId, partidaId).stream()
                .map(EscalacaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public void definirPrincipal(UUID clubeId, UUID partidaId, Versao versao) {
        repositorio.desmarcarPrincipal(clubeId, partidaId);
        repositorio.marcarPrincipal(clubeId, partidaId, versao);
    }

    @Override
    public Optional<Escalacao> anteriorA(UUID clubeId, UUID partidaId) {
        return repositorio.anteriorA(clubeId, partidaId).map(EscalacaoEntidade::paraDominio);
    }

    @Override
    public Escalacao salvar(Escalacao escalacao) {
        EscalacaoEntidade entidade =
                repositorio.findById(escalacao.id()).orElseGet(() -> EscalacaoEntidade.nova(escalacao));
        entidade.copiar(escalacao);
        return repositorio.saveAndFlush(entidade).paraDominio();
    }
}
