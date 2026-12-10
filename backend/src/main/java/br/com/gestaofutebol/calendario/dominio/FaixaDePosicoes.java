package br.com.gestaofutebol.calendario.dominio;

/**
 * Posições finais que ainda cabem no campeonato (T033). As "encontradas" têm um exemplo de resultados
 * conferido na tabela de verdade; as "provadas" são o limite que nenhum resultado ultrapassa. Quando as duas
 * coincidem, a resposta é exata.
 */
public record FaixaDePosicoes(
        int melhorProvada, int melhorEncontrada, int piorEncontrada, int piorProvada, Metodo metodo) {

    public enum Metodo {
        /** Todos os resultados que importam foram testados. */
        ENUMERACAO,
        /** Busca que descarta só o que não pode mudar a resposta. */
        BUSCA,
        /** A busca parou no limite de passos: pode sobrar dúvida, e ela aparece como indefinida. */
        BUSCA_INTERROMPIDA
    }

    public enum Situacao {
        GARANTIDO,
        POSSIVEL,
        IMPOSSIVEL,
        /** Sem prova num sentido nem no outro. Nunca é apresentado como certeza. */
        INDEFINIDO
    }

    public FaixaDePosicoes {
        if (melhorProvada > melhorEncontrada || melhorEncontrada > piorEncontrada || piorEncontrada > piorProvada) {
            throw new IllegalArgumentException("faixa de posições incoerente");
        }
    }

    /** Situação matemática de terminar na posição {@code limite} ou melhor. */
    public Situacao terminarAte(int limite) {
        if (piorProvada <= limite) {
            return Situacao.GARANTIDO;
        }
        if (melhorProvada > limite) {
            return Situacao.IMPOSSIVEL;
        }
        return melhorEncontrada <= limite && piorEncontrada > limite ? Situacao.POSSIVEL : Situacao.INDEFINIDO;
    }

    public boolean exata() {
        return melhorProvada == melhorEncontrada && piorEncontrada == piorProvada;
    }
}
