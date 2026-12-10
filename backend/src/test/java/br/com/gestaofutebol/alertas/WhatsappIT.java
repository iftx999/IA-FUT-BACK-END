package br.com.gestaofutebol.alertas;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.alertas.aplicacao.AlertaServico;
import br.com.gestaofutebol.alertas.aplicacao.DespachoDeWhatsapp;
import br.com.gestaofutebol.alertas.dominio.Fato;
import br.com.gestaofutebol.alertas.dominio.whatsapp.FalhaNoWhatsappException;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.FilaDeEventos;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import br.com.gestaofutebol.suporte.WhatsappProgramavel;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** T031: consentimento com código, envio, saída, limite, falha e retorno do provedor (simulado). */
@TesteDeIntegracao
class WhatsappIT {

    private static final String BASE = "/api/v1/notificacoes/whatsapp";
    private static final String WEBHOOK = "/api/v1/whatsapp/webhook";

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    @Autowired
    AlertaServico alertas;

    @Autowired
    DespachoDeWhatsapp despacho;

    @Autowired
    WhatsappProgramavel whatsapp;

    @Autowired
    FilaDeEventos fila;

    @Autowired
    JdbcTemplate jdbc;

    Clube clube;
    Usuario gestor;
    Usuario comissao;
    Atleta joao;
    /** Um por teste: o número é global no provedor simulado. */
    String numero;

    @BeforeEach
    void preparar() {
        whatsapp.limpar();
        clube = cenario.novoClube();
        gestor = cenario.novoUsuario(clube.id(), Perfil.GESTOR);
        comissao = cenario.novoUsuario(clube.id(), Perfil.COMISSAO_TECNICA);
        joao = cenario.novoAtleta(clube.id(), "João Pedro", Posicao.VOLANTE);
        numero = "55859" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
    }

    private ResultActions json(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder pedido, Usuario u, String corpo)
            throws Exception {
        return mvc.perform(pedido.header("Authorization", bearer(mvc, u))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private ResultActions pedir(Usuario u, String telefone) throws Exception {
        return json(post(BASE), u, "{\"telefone\":\"+" + telefone + "\",\"aceito\":true,\"termoVersao\":1}");
    }

    private ResultActions confirmar(Usuario u, String codigo) throws Exception {
        return json(post(BASE + "/confirmacao"), u, "{\"codigo\":\"" + codigo + "\"}");
    }

    private void entrar(Usuario u, String telefone) throws Exception {
        pedir(u, telefone).andExpect(status().isOk());
        confirmar(u, whatsapp.ultimoCodigo(telefone)).andExpect(status().isOk());
    }

    private void escolher(Usuario u, boolean painel, String extra, String... tipos) throws Exception {
        String lista = java.util.Arrays.stream(tipos)
                .map(t -> "{\"tipo\":\"" + t + "\",\"painel\":" + painel + ",\"email\":false,\"whatsapp\":true}")
                .collect(java.util.stream.Collectors.joining(","));
        json(put("/api/v1/notificacoes/preferencias"), u, "{\"tipos\":[" + lista + "]" + extra + "}")
                .andExpect(status().isOk());
    }

    private void pendurado() {
        cenario.noClube(
                clube.id(),
                () -> alertas.registrar(
                        new Fato.AtletaPendurado(clube.id(), joao.id(), joao.nome(), "Série A", UUID.randomUUID())));
    }

    private List<Map<String, Object>> envios() {
        return cenario.noClube(
                clube.id(),
                () -> jdbc.queryForList(
                        "SELECT * FROM whatsapp_envio WHERE clube_id = ? AND notificacao_id IS NOT NULL"
                                + " ORDER BY enviar_em, id",
                        clube.id()));
    }

    private List<String> situacoes() {
        return envios().stream().map(e -> (String) e.get("situacao")).toList();
    }

    /** O despacho roda depois do commit, em outra thread. */
    private static void aguardar(BooleanSupplier condicao) throws InterruptedException {
        Instant limite = Instant.now().plusSeconds(10);
        while (!condicao.getAsBoolean() && Instant.now().isBefore(limite)) {
            Thread.sleep(50);
        }
        assertThat(condicao.getAsBoolean()).isTrue();
    }

    private ResultActions webhook(String corpo) throws Exception {
        return mvc.perform(post(WEBHOOK)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Hub-Signature-256", "sha256=" + assinar(corpo, "segredo-de-teste"))
                .content(corpo));
    }

    private static String assinar(String corpo, String segredo) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(corpo.getBytes(StandardCharsets.UTF_8)));
    }

    private static String retorno(String id, String situacao) {
        return """
                {"entry":[{"changes":[{"field":"messages","value":{"statuses":[
                {"id":"%s","status":"%s","errors":[{"code":131026,"title":"x"}]}]}}]}]}""".formatted(id, situacao);
    }

    private static String resposta(String de, String texto) {
        return """
                {"entry":[{"changes":[{"field":"messages","value":{"messages":[
                {"from":"%s","type":"text","text":{"body":"%s"}}]}}]}]}""".formatted(de, texto);
    }

    @Test
    void soRecebeQuemConsentiuConfirmouEEscolheu() throws Exception {
        escolher(comissao, true, "", "PENDURADO");
        pendurado();
        // Escolheu o tipo, mas sem consentimento.
        assertThat(envios()).isEmpty();

        json(get(BASE), comissao, "")
                .andExpect(jsonPath("$.disponivel").value(true))
                .andExpect(jsonPath("$.telefone").isEmpty())
                .andExpect(jsonPath("$.termo").value(containsString("SAIR")));
        json(post(BASE), comissao, "{\"telefone\":\"+" + numero + "\",\"aceito\":false,\"termoVersao\":1}")
                .andExpect(status().isBadRequest());
        json(post(BASE), comissao, "{\"telefone\":\"+" + numero + "\",\"aceito\":true,\"termoVersao\":99}")
                .andExpect(status().isConflict());

        pedir(comissao, numero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefone").isEmpty())
                .andExpect(jsonPath("$.aguardandoCodigo").value("•••• " + numero.substring(9)))
                .andExpect(content().string(not(containsString(numero))));
        pendurado();
        // Pediu, mas não confirmou.
        assertThat(envios()).isEmpty();

        String codigo = whatsapp.ultimoCodigo(numero);
        confirmar(comissao, codigo.equals("000000") ? "111111" : "000000").andExpect(status().isBadRequest());
        confirmar(gestor, codigo).andExpect(status().isConflict());
        confirmar(comissao, codigo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefone").value("•••• " + numero.substring(9)))
                .andExpect(jsonPath("$.desde").isNotEmpty())
                .andExpect(jsonPath("$.aguardandoCodigo").isEmpty());

        pendurado();
        aguardar(() -> whatsapp.alertasPara(numero).size() == 1);
        var mensagem = whatsapp.alertasPara(numero).getFirst().mensagem();
        assertThat(mensagem.modelo()).isEqualTo("gf_pendurado");
        assertThat(mensagem.parametros())
                .containsExactly("João Pedro está pendurado", "Mais um amarelo em Série A e cumpre suspensão.");
        assertThat(mensagem.botao()).isEqualTo("notificacoes");
        aguardar(() -> situacoes().equals(List.of("ENVIADO")));

        // Consentimento registrado com data, termo e origem; número só cifrado.
        Map<String, Object> linha = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForMap("SELECT * FROM whatsapp_consentimento WHERE usuario_id = ?", comissao.id()));
        assertThat(linha.get("confirmado_em")).isNotNull();
        assertThat(linha).containsEntry("termo_versao", 1).containsEntry("origem", "TELA_DE_PREFERENCIAS");
        assertThat(new String((byte[]) linha.get("telefone_cifrado"), StandardCharsets.ISO_8859_1))
                .doesNotContain(numero);
    }

    @Test
    void codigoTrancaDepoisDeMuitosErrosEPedidosTemLimite() throws Exception {
        pedir(comissao, numero);
        String certo = whatsapp.ultimoCodigo(numero);
        String errado = certo.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            confirmar(comissao, errado).andExpect(status().isBadRequest());
        }
        confirmar(comissao, certo).andExpect(status().isConflict());
        for (int i = 0; i < 4; i++) {
            pedir(comissao, numero).andExpect(status().isOk());
        }
        pedir(comissao, numero).andExpect(status().isConflict());
    }

    @Test
    void sairInterrompeNaHoraInclusiveOQueEstavaNaFila() throws Exception {
        entrar(comissao, numero);
        LocalTime agora = LocalTime.now(Calendario.FUSO).withNano(0);
        escolher(
                comissao,
                false,
                ",\"silencioInicio\":\"%s\",\"silencioFim\":\"%s\"".formatted(agora.minusHours(1), agora.plusHours(1)),
                "PENDURADO");
        pendurado();
        // Horário silencioso: fica na fila.
        assertThat(situacoes()).containsExactly("PENDENTE");
        // O alerta só de WhatsApp não aparece no painel.
        json(get("/api/v1/notificacoes"), comissao, "").andExpect(jsonPath("$.itens", hasSize(0)));

        json(delete(BASE), comissao, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefone").isEmpty());
        cenario.noClube(
                clube.id(),
                () -> jdbc.update(
                        "UPDATE whatsapp_envio SET enviar_em = now()" + " WHERE situacao = 'PENDENTE' AND clube_id = ?",
                        clube.id()));
        despacho.enviarDevidas(clube.id());

        assertThat(whatsapp.alertasPara(numero)).isEmpty();
        assertThat(situacoes()).containsExactly("CANCELADO");
        // O que ele deixou de receber aparece no painel.
        json(get("/api/v1/notificacoes"), comissao, "").andExpect(jsonPath("$.itens", hasSize(1)));
        // Novos alertas nem entram na fila, e o número foi descartado.
        pendurado();
        assertThat(envios()).hasSize(1);
        Map<String, Object> linha = cenario.noClube(
                clube.id(),
                () -> jdbc.queryForMap("SELECT * FROM whatsapp_consentimento WHERE usuario_id = ?", comissao.id()));
        assertThat(linha.get("telefone_cifrado")).isNull();
        assertThat(linha.get("telefone_indice")).isNull();
        assertThat(linha).containsEntry("encerrado_por", "TELA_DE_PREFERENCIAS");
    }

    @Test
    void respostaSairVemDoProvedorEMesmoSemONonoDigito() throws Exception {
        entrar(comissao, numero);
        escolher(comissao, true, "", "PENDURADO");
        String contaAntiga = numero.substring(0, 4) + numero.substring(5);

        webhook(resposta(contaAntiga, "bom dia")).andExpect(status().isOk());
        json(get(BASE), comissao, "").andExpect(jsonPath("$.telefone").isNotEmpty());
        webhook(resposta(contaAntiga, " Sair. ")).andExpect(status().isOk());
        json(get(BASE), comissao, "").andExpect(jsonPath("$.telefone").isEmpty());

        pendurado();
        assertThat(envios()).isEmpty();
    }

    @Test
    void alertaDeLesaoSaiSemDadoClinico() throws Exception {
        String diagnostico = "Estiramento grau 2 " + UUID.randomUUID();
        Usuario medico = cenario.novoUsuario(clube.id(), Perfil.MEDICO);
        entrar(comissao, numero);
        escolher(comissao, true, "", "LESAO");
        json(
                        post("/api/v1/atletas/" + joao.id() + "/lesoes"),
                        medico,
                        "{\"tipo\":\"%s\",\"data\":\"%s\",\"previsaoRetorno\":\"2099-01-20\"}"
                                .formatted(diagnostico, LocalDate.now(Calendario.FUSO)))
                .andExpect(status().isCreated());
        fila.aguardarAlertas(clube.id());

        aguardar(() -> whatsapp.alertasPara(numero).size() == 1);
        assertThat(whatsapp.alertasPara(numero).getFirst().mensagem().parametros())
                .containsExactly("João Pedro está indisponível", "Previsão de retorno: 20/01/2099.");
    }

    @Test
    void limiteDoDiaBloqueiaEAvisaOGestor() throws Exception {
        // Limite de 5 no ambiente de teste: o código já gastou 1.
        entrar(comissao, numero);
        escolher(comissao, false, "", "PENDURADO");
        for (int i = 1; i <= 6; i++) {
            pendurado();
            int esperados = i;
            aguardar(() -> situacoes().stream().noneMatch("PENDENTE"::equals) && envios().size() == esperados);
        }

        assertThat(whatsapp.alertasPara(numero)).hasSize(4);
        assertThat(situacoes()).filteredOn("BLOQUEADO"::equals).hasSize(2);
        // Os bloqueados aparecem no painel, mesmo de quem escolheu só WhatsApp.
        json(get("/api/v1/notificacoes"), comissao, "").andExpect(jsonPath("$.itens", hasSize(2)));
        // Um aviso perto do fim (80%) e um quando acabou; o segundo bloqueio não repete.
        json(get("/api/v1/notificacoes?tamanho=50"), gestor, "")
                .andExpect(jsonPath("$.itens[?(@.tipo=='LIMITE_WHATSAPP')]", hasSize(2)))
                .andExpect(
                        jsonPath("$.itens[?(@.titulo=='O limite de mensagens do WhatsApp acabou hoje')]", hasSize(1)))
                .andExpect(jsonPath(
                        "$.itens[?(@.titulo=='O limite de mensagens do WhatsApp está perto do fim')]", hasSize(1)));
        json(get("/api/v1/alertas/whatsapp/uso"), gestor, "")
                .andExpect(jsonPath("$.mensagens").value(5))
                .andExpect(jsonPath("$.limite").value(5))
                .andExpect(jsonPath("$.bloqueadas").value(2));
        // Sem cota, nem código novo sai.
        pedir(gestor, "5585988887777").andExpect(status().isConflict());
    }

    @Test
    void falhaFicaRegistradaENaoDerrubaOMotor() throws Exception {
        entrar(comissao, numero);
        escolher(comissao, false, "", "PENDURADO");
        whatsapp.falharCom(new FalhaNoWhatsappException("META_131026", true));
        pendurado();
        aguardar(() -> situacoes().equals(List.of("FALHOU")));
        assertThat(envios().getFirst()).containsEntry("motivo", "META_131026").containsEntry("tentativas", 1);
        // O gestor recebeu normalmente, e o alerta que falhou aparece no painel da comissão.
        json(get("/api/v1/notificacoes"), gestor, "").andExpect(jsonPath("$.itens", hasSize(1)));
        json(get("/api/v1/notificacoes"), comissao, "").andExpect(jsonPath("$.itens", hasSize(1)));
        // Mensagem que não saiu não conta no limite (só o código).
        json(get("/api/v1/alertas/whatsapp/uso"), gestor, "")
                .andExpect(jsonPath("$.mensagens").value(1))
                .andExpect(jsonPath("$.falhas").value(1));

        // Falha passageira: tenta de novo até o máximo (2 no ambiente de teste).
        whatsapp.falharCom(new FalhaNoWhatsappException("SEM_RESPOSTA", false));
        pendurado();
        aguardar(() -> envios().size() == 2 && ((Number) envios().get(1).get("tentativas")).intValue() >= 1);
        despacho.enviarDevidas(clube.id());
        aguardar(() -> situacoes().equals(List.of("FALHOU", "FALHOU")));
        assertThat(envios().get(1)).containsEntry("tentativas", 2);

        // Número recusado já no código: nada fica gravado.
        pedir(gestor, "5585988887777").andExpect(status().isBadGateway());
        json(get(BASE), gestor, "").andExpect(jsonPath("$.aguardandoCodigo").isEmpty());
    }

    @Test
    void retornoDoProvedorExigeAssinaturaESoAvanca() throws Exception {
        entrar(comissao, numero);
        escolher(comissao, false, "", "PENDURADO");
        pendurado();
        aguardar(() -> situacoes().equals(List.of("ENVIADO")));
        String id = whatsapp.alertasPara(numero).getFirst().id();

        String lido = retorno(id, "read");
        mvc.perform(post(WEBHOOK).contentType(MediaType.APPLICATION_JSON).content(lido))
                .andExpect(status().isForbidden());
        mvc.perform(post(WEBHOOK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", "sha256=" + assinar(lido, "outro-segredo"))
                        .content(lido))
                .andExpect(status().isForbidden());
        assertThat(situacoes()).containsExactly("ENVIADO");

        webhook(lido).andExpect(status().isOk());
        assertThat(situacoes()).containsExactly("LIDO");
        // Fora de ordem e mensagem de outro sistema: ignorados.
        webhook(retorno(id, "delivered")).andExpect(status().isOk());
        webhook(retorno("wamid.desconhecido", "failed")).andExpect(status().isOk());
        assertThat(situacoes()).containsExactly("LIDO");

        // Falha que só aparece na entrega.
        pendurado();
        aguardar(() -> whatsapp.alertasPara(numero).size() == 2 && !situacoes().contains("PENDENTE"));
        webhook(retorno(whatsapp.alertasPara(numero).get(1).id(), "failed")).andExpect(status().isOk());
        assertThat(situacoes()).containsExactlyInAnyOrder("LIDO", "FALHOU");
        json(get("/api/v1/notificacoes"), comissao, "").andExpect(jsonPath("$.itens", hasSize(1)));
    }

    @Test
    void cadastroDoWebhookConfereOToken() throws Exception {
        mvc.perform(get(WEBHOOK + "?hub.mode=subscribe&hub.verify_token=verificacao-de-teste&hub.challenge=123"))
                .andExpect(status().isOk())
                .andExpect(content().string("123"));
        mvc.perform(get(WEBHOOK + "?hub.mode=subscribe&hub.verify_token=errado&hub.challenge=123"))
                .andExpect(status().isForbidden());
    }
}
