package br.com.gestaofutebol.extracao.aplicacao;

import br.com.gestaofutebol.extracao.dominio.ItemDeTexto;
import br.com.gestaofutebol.extracao.dominio.LeitorDeItens;
import br.com.gestaofutebol.extracao.dominio.TextosColetados;
import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.ProcessadorDeColeta;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Coleta concluída de fonte de texto (RSS): os itens novos entram na fila de extração. Não chama a IA
 * aqui, porque o processador roda dentro da transação; quem extrai é o {@link ExtratorDeFatos}.
 */
@Component
@EnableConfigurationProperties(PropriedadesDaExtracao.class)
public class TextosDosFeeds implements ProcessadorDeColeta {

    private final FontesDeDados fontes;
    private final ColetasBrutas coletas;
    private final LeitorDeItens leitor;
    private final TextosColetados textos;
    private final PropriedadesDaExtracao propriedades;
    private final Clock relogio;

    public TextosDosFeeds(
            FontesDeDados fontes,
            ColetasBrutas coletas,
            LeitorDeItens leitor,
            TextosColetados textos,
            PropriedadesDaExtracao propriedades,
            Clock relogio) {
        this.fontes = fontes;
        this.coletas = coletas;
        this.leitor = leitor;
        this.textos = textos;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    public String nome() {
        return "extracao-textos";
    }

    @Override
    public void processar(ColetaConcluida evento) {
        Optional<FonteDados> fonte = fontes.porId(evento.clubeId(), evento.fonteId());
        if (fonte.isEmpty() || !propriedades.conectores().contains(fonte.get().conector())) {
            return;
        }
        byte[] conteudo = coletas.conteudo(evento.clubeId(), evento.coletaId()).orElse(new byte[0]);
        List<ItemDeTexto> itens = leitor.ler(conteudo).stream()
                .limit(propriedades.itensPorColeta())
                .toList();
        textos.guardarNovos(evento.clubeId(), evento.fonteId(), evento.coletaId(), itens, Instant.now(relogio));
    }
}
