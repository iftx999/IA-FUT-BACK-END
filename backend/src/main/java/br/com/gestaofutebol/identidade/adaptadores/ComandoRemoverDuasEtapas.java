package br.com.gestaofutebol.identidade.adaptadores;

import java.io.PrintStream;
import java.util.function.Predicate;

/**
 * {@code remover-duas-etapas --email=...} (T041): para o gestor único que perdeu o celular e os códigos de
 * recuperação. Quem opera confirma antes, por outro canal, que o pedido é mesmo da pessoa.
 */
public final class ComandoRemoverDuasEtapas {

    public static final String NOME = "remover-duas-etapas";

    private static final String OPCAO = "--email=";

    private ComandoRemoverDuasEtapas() {}

    /**
     * @param remocao sobe a aplicação só quando o argumento está certo; falso se não havia o que remover
     * @return código de saída do processo
     */
    public static int executar(String[] args, PrintStream saida, PrintStream erro, Predicate<String> remocao) {
        String email = args.length == 1 && args[0].startsWith(OPCAO)
                ? args[0].substring(OPCAO.length()).strip()
                : "";
        if (email.isEmpty()) {
            erro.println("Uso: " + NOME + " --email=pessoa@clube.com.br");
            return 2;
        }
        try {
            if (!remocao.test(email)) {
                erro.println("Nada mudou: esta pessoa não usa a verificação em duas etapas.");
                return 1;
            }
            saida.println("Verificação em duas etapas removida. As sessões abertas foram encerradas.");
            return 0;
        } catch (RuntimeException e) {
            erro.println("Nada mudou. " + e.getMessage());
            return 1;
        }
    }
}
