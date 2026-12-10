package br.com.gestaofutebol.ingestao.adaptadores.rss;

import java.io.ByteArrayInputStream;
import java.util.Optional;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Reconhece RSS 2.0, RSS 1.0 (RDF) e Atom pelo elemento raiz e conta os itens. Lê com DTD e entidades
 * externas desligadas (sem XXE). Não interpreta o texto: extrair fatos é da T022.
 */
final class LeitorDeFeed {

    /** @param titulo título do canal, se houver */
    record Feed(String formato, String titulo, int itens) {}

    private LeitorDeFeed() {}

    static Optional<Feed> ler(byte[] conteudo) {
        XMLInputFactory fabrica = XMLInputFactory.newFactory();
        fabrica.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        fabrica.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        fabrica.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, false);
        XMLStreamReader xml = null;
        try {
            xml = fabrica.createXMLStreamReader(new ByteArrayInputStream(conteudo));
            String formato = null;
            String titulo = null;
            int itens = 0;
            int profundidade = 0;
            while (xml.hasNext()) {
                int evento = xml.next();
                if (evento == XMLStreamReader.START_ELEMENT) {
                    profundidade++;
                    String nome = xml.getLocalName();
                    if (formato == null) {
                        formato = switch (nome) {
                            case "rss" -> "RSS";
                            case "RDF" -> "RSS 1.0";
                            case "feed" -> "Atom";
                            default -> null;
                        };
                        if (formato == null) {
                            return Optional.empty();
                        }
                    } else if (nome.equals("item") || nome.equals("entry")) {
                        itens++;
                    } else if (nome.equals("title") && titulo == null && profundidade <= 3 && itens == 0) {
                        titulo = xml.getElementText().strip();
                        profundidade--;
                    }
                } else if (evento == XMLStreamReader.END_ELEMENT) {
                    profundidade--;
                }
            }
            return formato == null ? Optional.empty() : Optional.of(new Feed(formato, titulo, itens));
        } catch (XMLStreamException | RuntimeException e) {
            return Optional.empty();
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
}
