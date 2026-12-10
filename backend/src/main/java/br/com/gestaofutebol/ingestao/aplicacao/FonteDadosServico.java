package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ConflitoException;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.RecursoNaoEncontradoException;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.ingestao.dominio.ColetaBruta;
import br.com.gestaofutebol.ingestao.dominio.ColetasBrutas;
import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import br.com.gestaofutebol.ingestao.dominio.FonteAlterada;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados.Inclusao;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.PoliticaDoCatalogo;
import br.com.gestaofutebol.ingestao.dominio.QuemAdicionaFontes;
import br.com.gestaofutebol.ingestao.dominio.RegrasDoCatalogo;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Catálogo de fontes do clube (T012, T020) e o histórico das coletas. Adicionar fonte segue a regra do
 * clube ({@link QuemAdicionaFontes}, padrão GESTOR e ANALISTA); ajustar uma fonte é do GESTOR, e ativar
 * ou pausar fica no painel (T019). Ao adicionar, o conector confere a URL (pode consultar a fonte, fora
 * da transação), o peso e o modo vazios assumem o padrão do tipo, imprensa nasce "só alertar" e fica
 * registrado quem adicionou e confirmou o direito de coletar.
 */
@Service
@EnableConfigurationProperties(PropriedadesDoCatalogo.class)
public class FonteDadosServico {

    /**
     * Dados editáveis de uma fonte. Peso e modo nulos: o padrão do tipo (ao adicionar) ou o valor atual
     * (ao alterar).
     */
    public record DadosDaFonte(
            String nome,
            TipoDeFonte tipo,
            String url,
            String conector,
            BigDecimal pesoDeConfianca,
            ModoDeUso modoDeUso,
            boolean ativa,
            List<Duration> antecedencias) {}

    /** Padrão de um tipo de fonte, para a tela. */
    public record PadraoDoTipo(
            TipoDeFonte tipo, BigDecimal pesoPadrao, ModoDeUso modoPadrao, boolean modoFixoNaCriacao) {}

    /** O que a tela precisa para adicionar: a regra do clube, os padrões por tipo e os conectores. */
    public record Catalogo(
            QuemAdicionaFontes quemAdiciona,
            boolean podeAdicionar,
            List<PadraoDoTipo> tipos,
            List<ConectorDeFonte> conectores) {}

    private final FontesDeDados fontes;
    private final ColetasBrutas coletas;
    private final ConectoresInstalados conectores;
    private final ContextoDeClube contexto;
    private final RegrasDoCatalogo regras;
    private final PermissaoDoCatalogo permissao;
    private final PoliticaDoCatalogo politica;
    private final TransactionTemplate transacao;
    private final PublicadorDeEventos eventos;
    private final Clock relogio;

    public FonteDadosServico(
            FontesDeDados fontes,
            ColetasBrutas coletas,
            ConectoresInstalados conectores,
            ContextoDeClube contexto,
            RegrasDoCatalogo regras,
            PermissaoDoCatalogo permissao,
            PropriedadesDoCatalogo propriedades,
            TransactionTemplate transacao,
            PublicadorDeEventos eventos,
            Clock relogio) {
        this.eventos = eventos;
        this.fontes = fontes;
        this.coletas = coletas;
        this.conectores = conectores;
        this.contexto = contexto;
        this.regras = regras;
        this.permissao = permissao;
        this.politica = propriedades.politica();
        this.transacao = transacao;
        this.relogio = relogio;
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA') or @permissaoDoCatalogo.podeAdicionar(authentication)")
    @Transactional(readOnly = true)
    public List<FonteDados> listar() {
        return fontes.doClube(contexto.clubeAtual());
    }

    /** Quem adicionou cada fonte (as anteriores à T020 não têm registro). */
    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA') or @permissaoDoCatalogo.podeAdicionar(authentication)")
    @Transactional(readOnly = true)
    public Map<UUID, Inclusao> inclusoes() {
        return fontes.inclusoes(contexto.clubeAtual());
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA') or @permissaoDoCatalogo.podeAdicionar(authentication)")
    public List<String> conectoresDisponiveis() {
        return conectores.codigos();
    }

    /** Regra de quem adiciona, padrões por tipo e conectores. Todos os perfis consultam. */
    public Catalogo catalogo(boolean podeAdicionar) {
        List<PadraoDoTipo> tipos = Arrays.stream(TipoDeFonte.values())
                .map(t -> new PadraoDoTipo(
                        t, politica.pesoPadrao(t), politica.modoPadrao(t), politica.modoFixoNaCriacao(t)))
                .toList();
        List<ConectorDeFonte> instalados = conectores.codigos().stream()
                .map(c -> conectores.porCodigo(c).orElseThrow())
                .toList();
        return new Catalogo(permissao.quemAdiciona(), podeAdicionar, tipos, instalados);
    }

    @PreAuthorize("hasRole('GESTOR')")
    public QuemAdicionaFontes alterarQuemAdiciona(QuemAdicionaFontes quem, UUID usuarioId) {
        Objects.requireNonNull(quem, "quem");
        UUID clubeId = contexto.clubeAtual();
        transacao.executeWithoutResult(s -> regras.salvar(clubeId, quem, usuarioId));
        return quem;
    }

    /**
     * Adiciona uma fonte ao catálogo do clube.
     *
     * @param direitoConfirmado quem adiciona confirma que o clube pode coletar da fonte (termos de uso)
     */
    @PreAuthorize("@permissaoDoCatalogo.podeAdicionar(authentication)")
    public FonteDados cadastrar(DadosDaFonte dados, UUID usuarioId, boolean direitoConfirmado) {
        if (!direitoConfirmado) {
            throw new IllegalArgumentException(
                    "Confirme que o clube tem direito de coletar desta fonte (termos de uso do site ou da API).");
        }
        UUID clubeId = contexto.clubeAtual();
        FonteDados nova = montar(
                UUID.randomUUID(),
                clubeId,
                dados,
                politica.pesoInicial(dados.tipo(), dados.pesoDeConfianca()),
                politica.modoInicial(dados.tipo(), dados.modoDeUso()));
        verificarUrl(nova);
        Instant agora = Instant.now(relogio);
        return transacao.execute(s -> {
            FonteDados gravada = gravar(clubeId, nova);
            fontes.registrarInclusao(clubeId, gravada.id(), usuarioId, agora);
            return gravada;
        });
    }

    @PreAuthorize("hasRole('GESTOR')")
    public FonteDados atualizar(UUID id, DadosDaFonte dados) {
        UUID clubeId = contexto.clubeAtual();
        FonteDados atual = transacao
                .execute(s -> fontes.porId(clubeId, id))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Fonte"));
        FonteDados alterada = montar(
                id,
                clubeId,
                dados,
                dados.pesoDeConfianca() != null ? dados.pesoDeConfianca() : atual.pesoDeConfianca(),
                dados.modoDeUso() != null ? dados.modoDeUso() : atual.modoDeUso());
        if (!Objects.equals(atual.url(), alterada.url()) || !atual.conector().equals(alterada.conector())) {
            verificarUrl(alterada);
        }
        return transacao.execute(s -> {
            FonteDados gravada = gravar(clubeId, alterada);
            FonteAlterada mudanca = FonteAlterada.entre(atual, gravada);
            if (mudanca != null) {
                eventos.publicar(mudanca);
            }
            return gravada;
        });
    }

    @PreAuthorize("hasAnyRole('GESTOR', 'ANALISTA')")
    @Transactional(readOnly = true)
    public Pagina<ColetaBruta> coletas(UUID fonteId, PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        if (fonteId != null) {
            fontes.porId(clubeId, fonteId).orElseThrow(() -> new RecursoNaoEncontradoException("Fonte"));
        }
        return coletas.listar(clubeId, fonteId, pedido);
    }

    private FonteDados montar(UUID id, UUID clubeId, DadosDaFonte d, BigDecimal peso, ModoDeUso modo) {
        if (conectores.porCodigo(d.conector()).isEmpty()) {
            throw new IllegalArgumentException("conector desconhecido: " + d.conector());
        }
        return new FonteDados(
                id, clubeId, d.nome(), d.tipo(), d.url(), d.conector(), peso, modo, d.ativa(), d.antecedencias());
    }

    /** O conector diz se sabe coletar da URL; sem URL, só passa se o conector não exige. */
    private void verificarUrl(FonteDados fonte) {
        ConectorDeFonte conector = conectores.porCodigo(fonte.conector()).orElseThrow();
        if (fonte.url() == null && !conector.exigeUrl()) {
            return;
        }
        conector.verificarUrl(fonte.url());
    }

    private FonteDados gravar(UUID clubeId, FonteDados fonte) {
        boolean nomeEmUso = fontes.doClube(clubeId).stream()
                .anyMatch(f -> !f.id().equals(fonte.id()) && f.nome().equalsIgnoreCase(fonte.nome()));
        if (nomeEmUso) {
            throw new ConflitoException("Já existe uma fonte com esse nome.");
        }
        return fontes.salvar(fonte);
    }
}
