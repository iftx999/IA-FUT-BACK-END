package br.com.gestaofutebol.alertas.dominio.whatsapp;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Porta dos consentimentos. Quem grava cifra o número; quem lê recebe o número aberto. */
public interface Consentimentos {

    void criar(Consentimento pendente);

    Optional<Consentimento> ativo(UUID clubeId, UUID usuarioId);

    /**
     * O ativo, travado até o fim da transação: quem sair espera a mensagem em curso, e nenhuma outra sai
     * depois disso.
     */
    Optional<Consentimento> ativoParaEnvio(UUID clubeId, UUID usuarioId);

    /** O que espera o código, travado (duas tentativas ao mesmo tempo contam as duas). */
    Optional<Consentimento> pendente(UUID clubeId, UUID usuarioId);

    /** Quais destes usuários têm consentimento ativo. */
    Set<UUID> comAtivo(UUID clubeId, Collection<UUID> usuarioIds);

    int pedidosDesde(UUID clubeId, UUID usuarioId, Instant desde);

    void registrarTentativa(UUID clubeId, UUID id);

    void confirmar(UUID clubeId, UUID id, Instant quando);

    void encerrar(UUID clubeId, UUID id, Consentimento.Encerramento por, Instant quando);

    /** Encerra o ativo e o pendente do usuário. Não abre o número. @return quantos */
    int encerrarDoUsuario(UUID clubeId, UUID usuarioId, Consentimento.Encerramento por, Instant quando);

    /** Encerra todos deste número no clube. @return quantos */
    int encerrarDoTelefone(UUID clubeId, Telefone telefone, Consentimento.Encerramento por, Instant quando);

    /** Clubes em que este número tem consentimento aberto. Não exige clube no contexto. */
    List<UUID> clubesDoTelefone(Telefone telefone);
}
