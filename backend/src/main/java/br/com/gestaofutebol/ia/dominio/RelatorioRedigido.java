package br.com.gestaofutebol.ia.dominio;

import java.util.List;

/**
 * Relatório validado pelo serviço de IA: as seções pedidas, todo parágrafo citando itens do dossiê e sem
 * número que não esteja neles. Quem recebe confere de novo antes de publicar.
 */
public record RelatorioRedigido(List<Secao> secoes, String modelo, String versaoPrompt, int tentativas) {

    public RelatorioRedigido {
        secoes = List.copyOf(secoes);
    }

    public record Secao(String codigo, List<Paragrafo> paragrafos) {
        public Secao {
            paragrafos = List.copyOf(paragrafos);
        }
    }

    public record Paragrafo(String texto, List<String> citacoes) {
        public Paragrafo {
            citacoes = List.copyOf(citacoes);
        }
    }
}
