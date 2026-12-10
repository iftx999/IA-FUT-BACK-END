package br.com.gestaofutebol.tatica.dominio;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Escalação do clube para uma partida. {@code titulares} tem um atleta por vaga da formação, na
 * ordem das vagas; {@code reservas}, na ordem do banco. Nenhum atleta aparece duas vezes. A partida
 * pode ter as versões A e B; só a {@code principal} é a do jogo, e é ela que os outros módulos leem.
 */
public record Escalacao(
        UUID id,
        UUID clubeId,
        UUID partidaId,
        Versao versao,
        boolean principal,
        String formacao,
        List<UUID> titulares,
        List<UUID> reservas,
        Desenho desenho,
        Instant atualizadaEm) {

    public Escalacao {
        Objects.requireNonNull(id);
        Objects.requireNonNull(clubeId);
        Objects.requireNonNull(partidaId);
        Objects.requireNonNull(versao);
        Objects.requireNonNull(formacao);
        Objects.requireNonNull(desenho);
        Objects.requireNonNull(atualizadaEm);
        titulares = List.copyOf(titulares);
        reservas = List.copyOf(reservas);
    }

    /**
     * Monta a escalação validando as regras: 11 titulares, sem repetição, banco e setas
     * dentro dos {@code limites} e seta só de titular. Atletas ativos do clube são conferidos pelo serviço.
     */
    public static Escalacao montar(
            UUID idExistente,
            UUID clubeId,
            UUID partidaId,
            Versao versao,
            boolean principal,
            Formacao formacao,
            List<UUID> titulares,
            List<UUID> reservas,
            Desenho desenho,
            Limites limites,
            Instant agora) {
        if (titulares == null
                || titulares.size() != Formacao.TITULARES
                || titulares.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("a escalação precisa de " + Formacao.TITULARES + " titulares");
        }
        List<UUID> banco = reservas == null ? List.of() : reservas;
        if (banco.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("reserva sem atleta");
        }
        if (banco.size() > limites.reservas()) {
            throw new IllegalArgumentException("no máximo " + limites.reservas() + " reservas");
        }
        Set<UUID> vistos = new HashSet<>();
        for (UUID atleta : titulares) {
            if (!vistos.add(atleta)) {
                throw new IllegalArgumentException("atleta repetido na escalação");
            }
        }
        for (UUID atleta : banco) {
            if (!vistos.add(atleta)) {
                throw new IllegalArgumentException("atleta repetido na escalação");
            }
        }
        if (desenho.setas().size() > limites.setas()) {
            throw new IllegalArgumentException("no máximo " + limites.setas() + " setas");
        }
        if (!titulares.containsAll(desenho.setas().stream().map(Seta::atletaId).toList())) {
            throw new IllegalArgumentException("seta de atleta que não é titular");
        }
        return new Escalacao(
                idExistente == null ? UUID.randomUUID() : idExistente,
                clubeId,
                partidaId,
                versao,
                principal,
                formacao.codigo(),
                titulares,
                banco,
                desenho,
                agora);
    }

    public List<UUID> atletas() {
        return java.util.stream.Stream.concat(titulares.stream(), reservas.stream())
                .toList();
    }
}
