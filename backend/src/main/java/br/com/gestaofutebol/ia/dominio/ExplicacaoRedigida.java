package br.com.gestaofutebol.ia.dominio;

import java.util.List;

/** Explicação do cenário (T033), validada pelo serviço de IA. Quem recebe confere de novo antes de mostrar. */
public record ExplicacaoRedigida(List<Paragrafo> paragrafos, String modelo, String versaoPrompt, int tentativas) {

    public ExplicacaoRedigida {
        paragrafos = List.copyOf(paragrafos);
    }

    public record Paragrafo(String texto, List<String> citacoes) {
        public Paragrafo {
            citacoes = List.copyOf(citacoes);
        }
    }
}
