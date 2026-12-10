package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.springframework.boot.test.context.TestComponent;

/**
 * Conector falso dos testes de integração ({@value #CODIGO}). Cada fonte (pelo nome) recebe um
 * comportamento; sem comportamento, devolve um JSON com o nome do adversário.
 */
@TestComponent
public class ConectorProgramavel implements ConectorDeFonte {

    public static final String CODIGO = "teste";

    private final Map<UUID, Function<ContextoDeColeta, DadoBruto>> comportamentos = new ConcurrentHashMap<>();
    private final Map<UUID, AtomicInteger> chamadas = new ConcurrentHashMap<>();

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public boolean exigeUrl() {
        return false;
    }

    @Override
    public DadoBruto buscar(ContextoDeColeta contexto) {
        UUID fonte = contexto.fonte().id();
        chamadas.computeIfAbsent(fonte, f -> new AtomicInteger()).incrementAndGet();
        return comportamentos.getOrDefault(fonte, ConectorProgramavel::padrao).apply(contexto);
    }

    public void quando(UUID fonteId, Function<ContextoDeColeta, DadoBruto> comportamento) {
        comportamentos.put(fonteId, comportamento);
    }

    public void sempreFalha(UUID fonteId) {
        quando(fonteId, c -> {
            throw new IllegalStateException("fonte fora do ar");
        });
    }

    /** Volta ao comportamento padrão (coleta dá certo). */
    public void normal(UUID fonteId) {
        comportamentos.remove(fonteId);
    }

    public int chamadas(UUID fonteId) {
        AtomicInteger n = chamadas.get(fonteId);
        return n == null ? 0 : n.get();
    }

    private static DadoBruto padrao(ContextoDeColeta c) {
        String json = "{\"adversario\":\"" + c.partida().adversarioNome() + "\"}";
        return new DadoBruto(json.getBytes(StandardCharsets.UTF_8), "application/json", "https://fonte.teste/jogo");
    }
}
