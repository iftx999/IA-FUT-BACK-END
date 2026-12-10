package br.com.gestaofutebol.ingestao.adaptadores.rss;

import br.com.gestaofutebol.ingestao.dominio.ColetaRecusadaException;
import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.ingestao.dominio.EnderecoDeFonte;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Feed RSS ou Atom de imprensa ou indicado pelo clube (T020). Busca o feed inteiro e o guarda como veio;
 * extrair os fatos do texto é da T022. Antes de cada requisição confere que o endereço não é interno,
 * inclusive depois de resolver o nome (o servidor não pode ser usado para alcançar a rede interna).
 * Redirecionamento não é seguido: o clube cadastra o endereço final.
 */
@Component
@EnableConfigurationProperties(PropriedadesDoRss.class)
class ConectorRss implements ConectorDeFonte {

    static final String CODIGO = "rss";

    private final PropriedadesDoRss propriedades;
    private final HttpClient http;

    ConectorRss(PropriedadesDoRss propriedades) {
        this.propriedades = propriedades;
        this.http = HttpClient.newBuilder()
                .connectTimeout(propriedades.timeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public String descricao() {
        return "Feed RSS ou Atom (imprensa, site do clube)";
    }

    @Override
    public String exemploDeUrl() {
        return "https://www.exemplo.com.br/rss/futebol.xml";
    }

    @Override
    public void verificarUrl(String url) {
        URI uri = EnderecoDeFonte.validar(url, propriedades.hostsLiberados());
        byte[] conteudo;
        try {
            conteudo = baixar(uri);
        } catch (ColetaRecusadaException | IllegalStateException e) {
            throw new IllegalArgumentException("Não foi possível ler o feed: " + e.getMessage());
        }
        LeitorDeFeed.Feed feed = LeitorDeFeed.ler(conteudo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "O endereço não devolve um feed RSS ou Atom. Procure o link “RSS” do site."));
        if (feed.itens() == 0) {
            throw new IllegalArgumentException("O feed está vazio: confira se é o feed de notícias certo.");
        }
    }

    @Override
    public DadoBruto buscar(ContextoDeColeta contexto) {
        URI uri;
        try {
            uri = EnderecoDeFonte.validar(contexto.fonte().url(), propriedades.hostsLiberados());
        } catch (IllegalArgumentException e) {
            throw new ColetaRecusadaException(e.getMessage());
        }
        byte[] conteudo = baixar(uri);
        if (LeitorDeFeed.ler(conteudo).isEmpty()) {
            throw new ColetaRecusadaException("a resposta não é um feed RSS ou Atom");
        }
        return new DadoBruto(conteudo, "application/rss+xml", uri.toString());
    }

    private byte[] baixar(URI uri) {
        exigirEnderecoPublico(uri);
        HttpRequest pedido = HttpRequest.newBuilder(uri)
                .timeout(propriedades.timeout())
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                .GET()
                .build();
        HttpResponse<InputStream> resposta;
        try {
            resposta = http.send(pedido, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException e) {
            throw new IllegalStateException("site indisponível (" + e.getClass().getSimpleName() + ")", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("busca interrompida", e);
        }
        int status = resposta.statusCode();
        try (InputStream corpo = resposta.body()) {
            if (status >= 300 && status < 400) {
                throw new ColetaRecusadaException("o endereço redireciona para "
                        + resposta.headers().firstValue("Location").orElse("outro lugar")
                        + "; cadastre o endereço final");
            }
            if (status == 429 || status >= 500) {
                throw new IllegalStateException("o site respondeu HTTP " + status);
            }
            if (status != 200) {
                throw new ColetaRecusadaException("o site recusou (HTTP " + status + ")");
            }
            return ler(corpo);
        } catch (IOException e) {
            throw new IllegalStateException("falha ao ler a resposta do site", e);
        }
    }

    private byte[] ler(InputStream corpo) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        byte[] bloco = new byte[8192];
        int lidos;
        while ((lidos = corpo.read(bloco)) != -1) {
            if (saida.size() + lidos > propriedades.tamanhoMaximo()) {
                throw new ColetaRecusadaException("o feed passa de " + propriedades.tamanhoMaximo() / 1024 + " KB");
            }
            saida.write(bloco, 0, lidos);
        }
        return saida.toByteArray();
    }

    /** O nome pode apontar para a rede interna mesmo sendo público: confere cada endereço resolvido. */
    private void exigirEnderecoPublico(URI uri) {
        String host = EnderecoDeFonte.normalizarHost(uri.getHost());
        if (propriedades.hostsLiberados().contains(host)) {
            return;
        }
        InetAddress[] enderecos;
        try {
            enderecos = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new ColetaRecusadaException("o site " + host + " não existe");
        }
        for (InetAddress e : enderecos) {
            if (e.isLoopbackAddress()
                    || e.isAnyLocalAddress()
                    || e.isLinkLocalAddress()
                    || e.isSiteLocalAddress()
                    || e.isMulticastAddress()
                    || EnderecoDeFonte.interno(e.getHostAddress())) {
                throw new ColetaRecusadaException("o site " + host + " aponta para um endereço interno");
            }
        }
    }
}
