package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.EscalacaoEmTexto;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Escalação que o adversário usou num jogo, lida do fato da fonte (T029).
 *
 * @param titulares do goleiro ao ataque, da direita para a esquerda em cada linha
 */
record EscalacaoUsada(
        UUID fatoId,
        UUID fonteId,
        UUID partidaId,
        Instant dataHora,
        SeloDoRelatorio selo,
        String formacao,
        List<Titular> titulares,
        List<String> reservas) {

    record Titular(String nome, LinhaDoCampo posicao) {}

    static Optional<EscalacaoUsada> de(FatoVerificado f, Instant dataHora) {
        return EscalacaoEmTexto.de(f.valor())
                .filter(e -> e.titulares().size() == DesenhoDaFormacao.TITULARES)
                .map(e -> {
                    boolean naGrade = e.titulares().stream().allMatch(t -> t.linha() != null && t.coluna() != null);
                    List<EscalacaoEmTexto.Titular> ordem = naGrade
                            ? e.titulares().stream()
                                    .sorted(Comparator.comparing(EscalacaoEmTexto.Titular::linha)
                                            .thenComparing(EscalacaoEmTexto.Titular::coluna, Comparator.reverseOrder()))
                                    .toList()
                            : e.titulares();
                    return new EscalacaoUsada(
                            f.id(),
                            f.origem().fonteId(),
                            f.partidaId(),
                            dataHora,
                            SeloDoRelatorio.de(f.confianca(), f.situacao()),
                            // Sem a grade, não há como saber quem ocupou cada lugar da formação.
                            naGrade && DesenhoDaFormacao.desenha(e.formacao()) ? e.formacao() : null,
                            ordem.stream()
                                    .map(t -> new Titular(
                                            t.nome(), t.posicao() == null ? null : LinhaDoCampo.valueOf(t.posicao())))
                                    .toList(),
                            e.reservas());
                });
    }

    List<String> nomes() {
        return titulares.stream().map(Titular::nome).toList();
    }
}
