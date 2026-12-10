package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.alertas.dominio.whatsapp.CanalWhatsapp;
import br.com.gestaofutebol.alertas.dominio.whatsapp.FalhaNoWhatsappException;
import br.com.gestaofutebol.alertas.dominio.whatsapp.ModeloDeMensagem;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Primary;

/** Provedor de WhatsApp dos testes de integração: nunca chama o real. Guarda o que saiu, por número. */
@TestComponent
@Primary
public class WhatsappProgramavel implements CanalWhatsapp {

    public record Enviada(String id, Mensagem mensagem) {}

    private final List<Enviada> enviadas = new CopyOnWriteArrayList<>();
    private volatile FalhaNoWhatsappException falha;

    public void falharCom(FalhaNoWhatsappException falha) {
        this.falha = falha;
    }

    public void limpar() {
        falha = null;
        enviadas.clear();
    }

    /** Alertas que chegaram ao número (sem os códigos de confirmação). */
    public List<Enviada> alertasPara(String numero) {
        return para(numero).stream()
                .filter(e -> !e.mensagem().modelo().equals(ModeloDeMensagem.CODIGO_DE_CONFIRMACAO))
                .toList();
    }

    public String ultimoCodigo(String numero) {
        return para(numero).stream()
                .filter(e -> e.mensagem().modelo().equals(ModeloDeMensagem.CODIGO_DE_CONFIRMACAO))
                .reduce((a, b) -> b)
                .orElseThrow()
                .mensagem()
                .parametros()
                .getFirst();
    }

    private List<Enviada> para(String numero) {
        return enviadas.stream()
                .filter(e -> e.mensagem().para().numero().equals(numero))
                .toList();
    }

    @Override
    public boolean disponivel() {
        return true;
    }

    @Override
    public String enviar(Mensagem mensagem) {
        if (falha != null) {
            throw falha;
        }
        String id = "wamid." + UUID.randomUUID();
        enviadas.add(new Enviada(id, mensagem));
        return id;
    }
}
