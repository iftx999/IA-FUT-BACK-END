package br.com.gestaofutebol.extracao.adaptadores.feed;

import br.com.gestaofutebol.extracao.dominio.ItemDeTexto;
import br.com.gestaofutebol.extracao.dominio.LeitorDeItens;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.springframework.stereotype.Component;

/**
 * Itens de RSS 2.0, RSS 1.0 e Atom. XML sem DTD nem entidade externa. O HTML do resumo vira texto
 * simples. A chave do item é o guid (ou id do Atom), depois o link, depois o título.
 */
@Component
public class LeitorDeFeedRss implements LeitorDeItens {

    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern ENTIDADE_NUMERICA = Pattern.compile("&#(x?)([0-9a-fA-F]+);");
    private static final Pattern ESPACOS = Pattern.compile("[ \\t\\x0B\\f\\r]+");
    private static final Pattern LINHAS = Pattern.compile("\\n\\s*\\n+");

    @Override
    public List<ItemDeTexto> ler(byte[] conteudo) {
        XMLInputFactory fabrica = XMLInputFactory.newFactory();
        fabrica.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        fabrica.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        fabrica.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, false);
        fabrica.setProperty(XMLInputFactory.IS_COALESCING, true);
        List<ItemDeTexto> itens = new ArrayList<>();
        XMLStreamReader xml = null;
        try {
            xml = fabrica.createXMLStreamReader(new ByteArrayInputStream(conteudo));
            Map<String, String> atual = null;
            while (xml.hasNext()) {
                int evento = xml.next();
                if (evento == XMLStreamReader.START_ELEMENT) {
                    String nome = xml.getLocalName();
                    if (nome.equals("item") || nome.equals("entry")) {
                        atual = new HashMap<>();
                    } else if (atual != null) {
                        lerCampo(xml, nome, atual);
                    }
                } else if (evento == XMLStreamReader.END_ELEMENT && atual != null) {
                    String nome = xml.getLocalName();
                    if (nome.equals("item") || nome.equals("entry")) {
                        item(atual).ifPresent(itens::add);
                        atual = null;
                    }
                }
            }
            return itens;
        } catch (XMLStreamException | RuntimeException e) {
            return itens;
        } finally {
            if (xml != null) {
                try {
                    xml.close();
                } catch (XMLStreamException e) {
                    // nada a liberar além do leitor
                }
            }
        }
    }

    private static void lerCampo(XMLStreamReader xml, String nome, Map<String, String> campos)
            throws XMLStreamException {
        switch (nome) {
            case "link" -> {
                String href = xml.getAttributeValue(null, "href");
                String rel = xml.getAttributeValue(null, "rel");
                if (href != null) {
                    if (rel == null || rel.equals("alternate")) {
                        campos.putIfAbsent("link", href.strip());
                    }
                } else {
                    campos.putIfAbsent("link", xml.getElementText().strip());
                }
            }
            case "guid", "id", "title", "pubDate", "published", "updated", "date" ->
                campos.putIfAbsent(nome, xml.getElementText().strip());
            case "description", "summary", "encoded", "content" -> {
                String texto = textoSimples(xml.getElementText());
                // O corpo mais longo vence (content:encoded costuma ser a matéria inteira).
                if (texto.length() > campos.getOrDefault("texto", "").length()) {
                    campos.put("texto", texto);
                }
            }
            default -> {}
        }
    }

    private static Optional<ItemDeTexto> item(Map<String, String> c) {
        String titulo = textoSimples(c.getOrDefault("title", ""));
        String texto = c.getOrDefault("texto", "");
        if (titulo.isBlank() && texto.isBlank()) {
            return Optional.empty();
        }
        String link = c.get("link");
        String identificador = primeiro(c.get("guid"), c.get("id"), link, titulo);
        Instant publicado = data(primeiro(c.get("pubDate"), c.get("published"), c.get("date"), c.get("updated")));
        return Optional.of(new ItemDeTexto(ItemDeTexto.chaveDe(identificador), link, titulo, texto, publicado));
    }

    private static String primeiro(String... valores) {
        for (String v : valores) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    static Instant data(String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return ZonedDateTime.parse(valor, DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant();
        } catch (DateTimeParseException e) {
            try {
                return OffsetDateTime.parse(valor).toInstant();
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }

    /** Tira as tags e decodifica as entidades mais comuns. */
    static String textoSimples(String html) {
        if (html == null) {
            return "";
        }
        String s = html.replaceAll("(?i)<br\\s*/?>|</p>|</div>|</li>", "\n");
        s = TAG.matcher(s).replaceAll(" ");
        s = s.replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'");
        Matcher m = ENTIDADE_NUMERICA.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            int codigo;
            try {
                codigo = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16);
            } catch (NumberFormatException e) {
                codigo = ' ';
            }
            m.appendReplacement(
                    sb,
                    Matcher.quoteReplacement(
                            Character.isValidCodePoint(codigo) ? new String(Character.toChars(codigo)) : " "));
        }
        m.appendTail(sb);
        s = sb.toString().replace("&amp;", "&");
        s = ESPACOS.matcher(s).replaceAll(" ");
        String junto = s.lines().map(String::strip).collect(Collectors.joining("\n"));
        return LINHAS.matcher(junto).replaceAll("\n\n").strip();
    }
}
