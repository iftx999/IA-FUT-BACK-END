package br.com.gestaofutebol.privacidade.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular.Situacao;
import br.com.gestaofutebol.privacidade.dominio.PedidoDoTitular.Tipo;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PedidoDoTitularTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 11);
    private static final UUID AUTOR = UUID.randomUUID();

    private static PedidoDoTitular registrar(Tipo tipo, String detalhe, LocalDate recebidoEm) {
        return PedidoDoTitular.registrar(
                UUID.randomUUID(), UUID.randomUUID(), tipo, detalhe, recebidoEm, 15, HOJE, AUTOR);
    }

    @Test
    void prazoContaDaDataEmQueOPedidoChegou() {
        var pedido = registrar(Tipo.ACESSO, " ", HOJE.minusDays(3));

        assertThat(pedido.prazo()).isEqualTo(HOJE.plusDays(12));
        assertThat(pedido.situacao()).isEqualTo(Situacao.ABERTO);
        assertThat(pedido.detalhe()).isNull();
    }

    @Test
    void venceNoDiaSeguinteAoPrazo() {
        var pedido = registrar(Tipo.ACESSO, null, HOJE);

        assertThat(pedido.vencido(pedido.prazo())).isFalse();
        assertThat(pedido.vencido(pedido.prazo().plusDays(1))).isTrue();
    }

    @Test
    void concluidoNaoVenceNemMudaDeNovo() {
        var concluido = registrar(Tipo.ACESSO, null, HOJE)
                .concluir(Situacao.ATENDIDO, " Cópia entregue em mãos. ", AUTOR, Instant.now());

        assertThat(concluido.resposta()).isEqualTo("Cópia entregue em mãos.");
        assertThat(concluido.vencido(HOJE.plusYears(1))).isFalse();
        assertThatThrownBy(() -> concluido.concluir(Situacao.RECUSADO, "x", AUTOR, Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void recusaPedidoIncompleto() {
        assertThatThrownBy(() -> registrar(Tipo.CORRECAO, "  ", HOJE)).hasMessageContaining("corrigir");
        assertThatThrownBy(() -> registrar(Tipo.ACESSO, null, HOJE.plusDays(1))).hasMessageContaining("futuro");
        assertThatThrownBy(() -> registrar(Tipo.ACESSO, "x".repeat(501), HOJE)).hasMessageContaining("500");
    }

    @Test
    void recusaConclusaoSemDecisaoOuSemResposta() {
        var pedido = registrar(Tipo.ACESSO, null, HOJE);

        assertThatThrownBy(() -> pedido.concluir(Situacao.ABERTO, "x", AUTOR, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pedido.concluir(Situacao.ATENDIDO, " ", AUTOR, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
