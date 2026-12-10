package br.com.gestaofutebol.carga.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.carga.dominio.ImportacaoDeCarga.Atleta;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class ImportacaoDeCargaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 8);
    private static final UUID JOAO = UUID.randomUUID();
    private static final UUID PEDRO = UUID.randomUUID();
    private static final Map<String, Atleta> ELENCO = Map.of(
            "joao pedro", new Atleta.Encontrado(JOAO),
            "pedro henrique", new Atleta.Encontrado(PEDRO),
            "lucas", new Atleta.Ambiguo());
    private static final Function<String, Atleta> BUSCA = nome -> ELENCO.getOrDefault(nome, new Atleta.NaoEncontrado());

    private static ImportacaoDeCarga.Resultado ler(String csv) {
        return ImportacaoDeCarga.ler(csv, BUSCA, HOJE);
    }

    @Test
    void leOPadraoDoExcelEmPortugues() {
        var r = ler("""
                Atleta;Data;Sessão;Minutos;Carga;PSE
                João Pedro;07/12/2026;1;75;412,5;6
                PEDRO HENRIQUE;2026-12-07;2;60;1.320;
                """);
        assertThat(r.erros()).isEmpty();
        assertThat(r.validas()).hasSize(2);
        var primeira = r.validas().getFirst();
        assertThat(primeira.atletaId()).isEqualTo(JOAO);
        assertThat(primeira.data()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(primeira.carga()).isEqualByComparingTo("412.5");
        assertThat(primeira.pse()).isEqualTo(6);
        var segunda = r.validas().get(1);
        assertThat(segunda.sessao()).isEqualTo(2);
        assertThat(segunda.carga()).isEqualByComparingTo(new BigDecimal("1320"));
        assertThat(segunda.pse()).isNull();
    }

    @Test
    void leComVirgulaEColunasEmOutraOrdemSemSessao() {
        var r = ler("""
                carga,minutos,data,atleta
                300.25,50,06/12/2026,"Joao Pedro"
                """);
        assertThat(r.erros()).isEmpty();
        assertThat(r.validas()).singleElement().satisfies(l -> {
            assertThat(l.sessao()).isEqualTo(1);
            assertThat(l.carga()).isEqualByComparingTo("300.25");
        });
    }

    @Test
    void linhasInvalidasNaoImpedemAsValidasECadaErroTemALinha() {
        var r = ler("""
                atleta;data;sessao;minutos;carga;pse
                João Pedro;07/12/2026;1;75;400;6
                Desconhecido;07/12/2026;1;75;400;6
                Lucas;07/12/2026;1;75;400;6
                Pedro Henrique;31/02/2026;1;75;400;6
                Pedro Henrique;09/12/2026;1;75;400;6
                Pedro Henrique;07/12/2026;1;0;400;6
                Pedro Henrique;07/12/2026;1;60;abc;6
                Pedro Henrique;07/12/2026;1;60;300;11

                João Pedro;07/12/2026;1;80;410;6
                Pedro Henrique;07/12/2026;4;60;300;5
                Pedro Henrique;06/12/2026;1;60;300;5
                """);
        assertThat(r.validas()).extracting(ImportacaoDeCarga.LinhaValida::linha).containsExactly(2, 13);
        assertThat(r.erros())
                .extracting(ImportacaoDeCarga.ErroDeLinha::linha)
                .containsExactly(3, 4, 5, 6, 7, 8, 9, 11, 12);
        assertThat(r.erros().get(0).mensagem()).contains("não encontrado");
        assertThat(r.erros().get(1).mensagem()).contains("mais de um atleta");
        assertThat(r.erros().get(2).mensagem()).contains("data inválida");
        assertThat(r.erros().get(3).mensagem()).contains("futuro");
        assertThat(r.erros().get(4).mensagem()).contains("minutos");
        assertThat(r.erros().get(5).mensagem()).contains("carga não é um número");
        assertThat(r.erros().get(6).mensagem()).contains("esforço percebido");
        assertThat(r.erros().get(7).mensagem()).contains("repetidos");
        assertThat(r.erros().get(8).mensagem()).contains("sessão");
    }

    @Test
    void cabecalhoSemColunaObrigatoria() {
        var r = ler("atleta;data;carga\nJoão Pedro;07/12/2026;300\n");
        assertThat(r.validas()).isEmpty();
        assertThat(r.erros()).singleElement().satisfies(e -> {
            assertThat(e.linha()).isEqualTo(1);
            assertThat(e.mensagem()).contains("minutos");
        });
    }

    @Test
    void arquivoVazioEBomUtf8() {
        assertThat(ler("").erros())
                .singleElement()
                .satisfies(e -> assertThat(e.mensagem()).contains("vazio"));
        var r = ler("﻿atleta;data;minutos;carga\nJoão Pedro;07/12/2026;60;300\n");
        assertThat(r.validas()).hasSize(1);
    }

    @Test
    void maisValoresQueColunas() {
        var r = ler("atleta;data;minutos;carga\nJoão Pedro;07/12/2026;60;300;extra\n");
        assertThat(r.erros())
                .singleElement()
                .satisfies(e -> assertThat(e.mensagem()).contains("mais valores"));
    }
}
