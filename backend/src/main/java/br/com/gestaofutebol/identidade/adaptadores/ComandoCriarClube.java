package br.com.gestaofutebol.identidade.adaptadores;

import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube.ClubeCriado;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube.Pedido;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Comando de terminal que cria um clube e convida o primeiro gestor (T038):
 *
 * <pre>java -jar backend.jar criar-clube --time="Fortaleza" --serie=A --gestor="Ana Lima" --email=ana@clube.com.br</pre>
 */
public final class ComandoCriarClube {

    public static final String NOME = "criar-clube";

    private static final Set<String> OPCOES = Set.of("time", "sigla", "clube", "serie", "gestor", "email");

    private static final String USO = """
            Uso: criar-clube --time="Nome do time" --serie=A|B --gestor="Nome" --email=pessoa@clube.com.br
            Opcionais:
              --sigla=XXX        cria um time novo com o nome de --time (sem isso, o time precisa estar no cadastro)
              --clube="Nome"     nome do clube, se for diferente do nome do time
            """;

    private ComandoCriarClube() {}

    /** @return nulo e a explicação na saída, se faltar ou sobrar algo */
    static Pedido ler(String[] args, PrintStream erro) {
        Map<String, String> opcoes = new HashMap<>();
        for (String arg : args) {
            int igual = arg.indexOf('=');
            String nome = arg.startsWith("--") && igual > 2 ? arg.substring(2, igual) : null;
            if (nome == null || !OPCOES.contains(nome)) {
                erro.println("Opção desconhecida: " + arg + "\n\n" + USO);
                return null;
            }
            String valor = arg.substring(igual + 1).strip();
            opcoes.put(nome, valor.isEmpty() ? null : valor);
        }
        for (String obrigatoria : new String[] {"time", "serie", "gestor", "email"}) {
            if (opcoes.get(obrigatoria) == null) {
                erro.println("Falta --" + obrigatoria + ".\n\n" + USO);
                return null;
            }
        }
        String serie = opcoes.get("serie").toUpperCase(Locale.ROOT);
        if (Arrays.stream(Serie.values()).noneMatch(s -> s.name().equals(serie))) {
            erro.println("A série deve ser A ou B.\n\n" + USO);
            return null;
        }
        if (!opcoes.get("email").matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            erro.println("O e-mail do gestor não é válido.\n\n" + USO);
            return null;
        }
        return new Pedido(
                opcoes.get("time"),
                opcoes.get("sigla"),
                opcoes.get("clube"),
                Serie.valueOf(serie),
                opcoes.get("gestor"),
                opcoes.get("email"));
    }

    /**
     * @param cadastro sobe a aplicação só quando os argumentos estão certos
     * @return código de saída do processo
     */
    public static int executar(
            String[] args, PrintStream saida, PrintStream erro, Function<Pedido, ClubeCriado> cadastro) {
        Pedido pedido = ler(args, erro);
        if (pedido == null) {
            return 2;
        }
        try {
            ClubeCriado criado = cadastro.apply(pedido);
            saida.println("Clube criado: " + criado.nome() + " (" + criado.clubeId() + ")");
            saida.println(
                    criado.emailEnviado()
                            ? "Convite enviado para " + pedido.emailDoGestor() + "."
                            : "O e-mail NÃO foi enviado. Entregue o link abaixo ao gestor por um canal seguro.");
            saida.println("Link para definir a senha (uso único, quem tiver o link entra como gestor):");
            saida.println("  " + criado.convite().endereco());
            return 0;
        } catch (RuntimeException e) {
            erro.println("Nada foi criado. " + e.getMessage());
            return 1;
        }
    }
}
