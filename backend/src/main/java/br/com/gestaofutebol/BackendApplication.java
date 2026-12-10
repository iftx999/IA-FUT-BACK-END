package br.com.gestaofutebol;

import br.com.gestaofutebol.identidade.adaptadores.ComandoCriarClube;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube;
import java.util.Arrays;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class BackendApplication {

    /**
     * Comando de terminal: sem servidor web, sem rotinas agendadas e sem consumir filas, para não coletar nem
     * avisar ninguém. Propriedade de sistema vence arquivo e variável de ambiente.
     */
    static final String[] SO_O_COMANDO = {
        "gf.agendamentos.ativos=false", "spring.rabbitmq.listener.simple.auto-startup=false", "logging.level.root=WARN"
    };

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals(ComandoCriarClube.NOME)) {
            System.exit(criarClube(Arrays.copyOfRange(args, 1, args.length)));
        }
        SpringApplication.run(BackendApplication.class, args);
    }

    private static int criarClube(String[] args) {
        return ComandoCriarClube.executar(args, System.out, System.err, pedido -> {
            for (String propriedade : SO_O_COMANDO) {
                String[] par = propriedade.split("=");
                System.setProperty(par[0], par[1]);
            }
            try (var contexto = semServidor()) {
                return contexto.getBean(CadastroDeClube.class).criar(pedido);
            }
        });
    }

    /** A aplicação sem porta aberta. Os argumentos são propriedades a mais ({@code --nome=valor}). */
    static ConfigurableApplicationContext semServidor(String... propriedades) {
        return new SpringApplicationBuilder(BackendApplication.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .run(propriedades);
    }
}
