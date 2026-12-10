package br.com.gestaofutebol.importacao.dominio;

import java.util.Set;

/**
 * Traduz a resposta original de uma fonte (gravada na coleta) para o {@link DadosImportados}. Um por
 * formato de fonte: o conector busca, o leitor interpreta. Fonte cujo conector não tem leitor não é
 * importada (por exemplo, imprensa, que vai para a IA na fase 3).
 */
public interface LeitorDeDados {

    /** Códigos de conector ({@code FonteDados.conector}) cujo conteúdo este leitor entende. */
    Set<String> conectores();

    /** @throws DadosInvalidosException se o conteúdo não estiver no formato esperado */
    DadosImportados ler(byte[] conteudo);
}
