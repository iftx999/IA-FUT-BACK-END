package br.com.gestaofutebol.extracao.dominio;

import java.util.List;

/** Lê os itens de texto do conteúdo bruto de uma coleta (feed RSS ou Atom). */
public interface LeitorDeItens {

    /** Vazio se o conteúdo não é um feed. Itens sem título nem texto são ignorados. */
    List<ItemDeTexto> ler(byte[] conteudo);
}
