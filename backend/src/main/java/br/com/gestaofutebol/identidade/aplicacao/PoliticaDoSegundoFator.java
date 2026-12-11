package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.Set;

/**
 * Regras da verificação em duas etapas, vindas da configuração.
 *
 * @param disponivel falso sem a chave que cifra os segredos
 * @param obrigatorios perfis que só usam o sistema com a verificação ativa
 * @param emissor nome que aparece no aplicativo autenticador
 */
public record PoliticaDoSegundoFator(boolean disponivel, Set<Perfil> obrigatorios, String emissor) {

    public PoliticaDoSegundoFator {
        obrigatorios = Set.copyOf(obrigatorios);
        if (!disponivel && !obrigatorios.isEmpty()) {
            throw new IllegalArgumentException(
                    "SEGUNDO_FATOR_PERFIS exige a verificação em duas etapas, mas SEGUNDO_FATOR_CHAVE está vazia");
        }
    }

    public boolean obriga(Perfil perfil) {
        return obrigatorios.contains(perfil);
    }
}
