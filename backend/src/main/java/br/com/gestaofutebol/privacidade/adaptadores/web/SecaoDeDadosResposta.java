package br.com.gestaofutebol.privacidade.adaptadores.web;

import br.com.gestaofutebol.compartilhado.dominio.SecaoDeDados;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

record SecaoDeDadosResposta(
        String titulo,
        String finalidade,
        List<String> colunas,

        @Schema(description = "Cada linha tem um texto por coluna, já escrito para leitura.")
        List<List<String>> linhas) {

    static SecaoDeDadosResposta de(SecaoDeDados secao) {
        return new SecaoDeDadosResposta(secao.titulo(), secao.finalidade(), secao.colunas(), secao.linhas());
    }
}
