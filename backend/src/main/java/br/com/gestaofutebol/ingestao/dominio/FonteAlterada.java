package br.com.gestaofutebol.ingestao.dominio;

import java.util.UUID;

/**
 * A fonte foi ativada, desativada ou teve o peso mudado (evento interno, na transação da mudança). A
 * verificação cruzada (T023) reavalia os fatos da fonte.
 */
public record FonteAlterada(UUID clubeId, UUID fonteId, boolean ativa, boolean ativacaoMudou, boolean pesoMudou) {

    /** Nulo se nada que importa aos fatos mudou. */
    public static FonteAlterada entre(FonteDados antes, FonteDados depois) {
        boolean ativacao = antes.ativa() != depois.ativa();
        boolean peso = antes.pesoDeConfianca().compareTo(depois.pesoDeConfianca()) != 0;
        return ativacao || peso
                ? new FonteAlterada(depois.clubeId(), depois.id(), depois.ativa(), ativacao, peso)
                : null;
    }
}
