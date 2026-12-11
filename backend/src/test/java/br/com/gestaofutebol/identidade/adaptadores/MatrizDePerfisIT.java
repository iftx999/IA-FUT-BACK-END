package br.com.gestaofutebol.identidade.adaptadores;

import static br.com.gestaofutebol.suporte.Autenticacao.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Placar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.carga.dominio.CargaTreino;
import br.com.gestaofutebol.carga.dominio.CargasDeTreino;
import br.com.gestaofutebol.carga.dominio.OrigemDaCarga;
import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Escudo;
import br.com.gestaofutebol.clube.dominio.Escudos;
import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.compartilhado.aplicacao.Calendario;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.identidade.dominio.CodigoTemporario;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.SegundosFatores;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import br.com.gestaofutebol.importacao.dominio.Equivalencia;
import br.com.gestaofutebol.importacao.dominio.Equivalencias;
import br.com.gestaofutebol.importacao.dominio.SituacaoDaEquivalencia;
import br.com.gestaofutebol.importacao.dominio.TipoDeEntidade;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.FontesDeDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.Tratamento;
import br.com.gestaofutebol.medico.dominio.Tratamentos;
import br.com.gestaofutebol.suporte.CaixaDeImagens;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.ComApiFootballLocal;
import br.com.gestaofutebol.suporte.ConectorProgramavel;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Matriz de acesso: para cada endpoint protegido e cada perfil, o status esperado (sucesso ou 403),
 * e 401 sem token. Todo endpoint protegido novo deve entrar em {@link #ENDPOINTS}.
 */
@TesteDeIntegracao
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MatrizDePerfisIT extends ComApiFootballLocal {

    private static final Set<Perfil> TODOS = EnumSet.allOf(Perfil.class);
    private static final Set<Perfil> GESTOR = EnumSet.of(Perfil.GESTOR);
    private static final Set<Perfil> EDITORES_DO_CALENDARIO = EnumSet.of(Perfil.GESTOR, Perfil.COMISSAO_TECNICA);
    private static final Set<Perfil> MEDICO = EnumSet.of(Perfil.MEDICO);
    private static final Set<Perfil> AUDITORES_DO_DADO_MEDICO = EnumSet.of(Perfil.MEDICO, Perfil.GESTOR);
    private static final Set<Perfil> LEITORES_DA_INGESTAO = EnumSet.of(Perfil.GESTOR, Perfil.ANALISTA);
    private static final Set<Perfil> PREPARACAO = EnumSet.of(Perfil.GESTOR, Perfil.PREPARACAO_FISICA);
    private static final Set<Perfil> RESUMO_DE_CARGA =
            EnumSet.of(Perfil.GESTOR, Perfil.PREPARACAO_FISICA, Perfil.COMISSAO_TECNICA);
    private static final Set<Perfil> LEITORES_DO_ADVERSARIO =
            EnumSet.of(Perfil.GESTOR, Perfil.COMISSAO_TECNICA, Perfil.ANALISTA);
    private static final Set<Perfil> EDITORES_DE_MINUTOS =
            EnumSet.of(Perfil.GESTOR, Perfil.COMISSAO_TECNICA, Perfil.PREPARACAO_FISICA);

    record Endpoint(HttpMethod metodo, String caminho, String corpo, Set<Perfil> permitidos) {

        @Override
        public String toString() {
            return metodo + " " + caminho;
        }
    }

    private static final String CORPO_CLUBE = "{\"nome\":\"Clube Renomeado\",\"serie\":\"B\"}";
    private static final String ID_DO_GESTOR = "{gestor}";
    private static final String ID_DO_ATLETA = "{atleta}";
    private static final String CORPO_ATLETA =
            "{\"nome\":\"Atleta Matriz\",\"posicao\":\"GOLEIRO\",\"dataNascimento\":\"2000-01-01\"}";
    private static final String CORPO_CONTRATO = "{\"inicio\":\"2026-01-01\",\"fim\":\"2027-12-31\"}";
    private static final String ID_DA_COMPETICAO = "{competicao}";
    private static final String ID_DA_PARTIDA = "{partida}";
    /** Competições que a matriz não edita: uma de pontos corridos e uma de mata-mata. */
    private static final String ID_DA_LIGA = "{liga}";

    private static final String ID_DA_COPA = "{copa}";
    /** Trocado por um valor novo a cada requisição (nomes que precisam ser únicos). */
    private static final String UNICO = "{unico}";

    private static final String CORPO_TIME = "{\"nome\":\"Time " + UNICO + "\",\"sigla\":\"TMZ\"}";
    private static final String CORPO_COMPETICAO =
            "{\"nome\":\"Competição " + UNICO + "\",\"temporada\":2027,\"tipo\":\"MATA_MATA\"}";
    private static final String CORPO_PARTIDA = "{\"competicaoId\":\"" + ID_DA_COMPETICAO
            + "\",\"rodada\":1,\"dataHora\":\"2027-04-18T16:00:00-03:00\",\"mandanteId\":\"{timeA}\",\"visitanteId\":\"{timeB}\"}";
    private static final String ID_DA_PARTIDA_DO_CLUBE = "{partidaDoClube}";
    /** Trocado por um cartão novo (de um atleta novo) a cada requisição, para cada DELETE ter o que apagar. */
    private static final String CARTAO_NOVO = "{cartaoNovo}";

    private static final String CORPO_CARTAO = "{\"atletaId\":\"" + ID_DO_ATLETA + "\",\"tipo\":\"AMARELO\"}";
    private static final String CORPO_RESULTADO =
            "{\"situacao\":\"EM_ANDAMENTO\",\"golsMandante\":0,\"golsVisitante\":0}";

    private static final String ID_DA_LESAO = "{lesao}";
    private static final String ID_DO_TRATAMENTO = "{tratamento}";
    private static final String CORPO_LESAO = "{\"tipo\":\"Lesão da matriz\",\"data\":\"{hoje}\"}";
    private static final String CORPO_SITUACAO_LESAO = "{\"situacao\":\"EM_RETORNO\"}";
    private static final String CORPO_TRATAMENTO =
            "{\"protocolo\":\"Fisioterapia\",\"inicio\":\"{hoje}\",\"responsavel\":\"Dra. Matriz\"}";

    private static final String CORPO_ESCALACAO =
            "{\"formacao\":\"4-3-3\",\"titulares\":[{titulares}],\"reservas\":[]}";

    private static final String ID_DA_FONTE = "{fonte}";
    private static final String CORPO_FONTE = "{\"nome\":\"Fonte " + UNICO
            + "\",\"tipo\":\"OFICIAL\",\"conector\":\"teste\",\"direitoDeColetaConfirmado\":true,\"pesoDeConfianca\":1,"
            + "\"modoDeUso\":\"ALIMENTA_RELATORIO\",\"ativa\":false,\"antecedenciasMin\":[1440]}";

    private static final String PERIODO = "?de=2026-01-01&ate=2026-01-31";
    private static final String CARGA_NOVA = "{cargaNova}";
    private static final String CORPO_REGRAS_DE_FADIGA =
            "{\"regras\":[{\"tipo\":\"JOGOS_NA_JANELA\",\"janelaDias\":7,\"limite\":3,\"nivel\":\"ALTA\",\"ativa\":true}]}";
    private static final String CORPO_CARGA = "{\"data\":\"2026-01-10\",\"atletas\":[{\"atletaId\":\"" + ID_DO_ATLETA
            + "\",\"minutos\":60,\"carga\":300}]}";

    static final Endpoint[] ENDPOINTS = {
        new Endpoint(HttpMethod.GET, "/api/v1/me", null, TODOS),
        // Iniciar, ativar e desativar (T041) dependem da senha e do código: perfis e fluxo no DuasEtapasIT.
        new Endpoint(HttpMethod.GET, "/api/v1/me/segundo-fator", null, TODOS),
        new Endpoint(HttpMethod.POST, "/api/v1/usuarios/{comDuasEtapas}/remover-duas-etapas", null, GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/usuarios", null, GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/usuarios/" + ID_DO_GESTOR, null, GESTOR),
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/usuarios",
                "{\"nome\":\"Convite da matriz\",\"email\":\"" + UNICO + "@teste.dev\",\"perfil\":\"ANALISTA\"}",
                GESTOR),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/usuarios/" + ID_DO_GESTOR,
                "{\"nome\":\"Gestor da Matriz\",\"perfil\":\"GESTOR\"}",
                GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/usuarios/" + ID_DO_GESTOR + "/historico", null, GESTOR),
        new Endpoint(HttpMethod.POST, "/api/v1/usuarios/{convidado}/convite", null, GESTOR),
        new Endpoint(HttpMethod.POST, "/api/v1/usuarios/{inativo}/reativar", null, GESTOR),
        new Endpoint(HttpMethod.POST, "/api/v1/usuarios/{aDesativar}/desativar", null, GESTOR),
        // Trocar a própria senha derruba a senha dos usuários da matriz: todos os perfis, no SenhaIT.
        new Endpoint(HttpMethod.GET, "/api/v1/clube", null, TODOS),
        new Endpoint(HttpMethod.PUT, "/api/v1/clube", CORPO_CLUBE, GESTOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/clube/cores", "{\"corPrimaria\":\"#1B5E20\"}", GESTOR),
        // Envio (multipart) e remoção do escudo: perfis testados no ClubeTemaIT.
        new Endpoint(HttpMethod.GET, "/api/v1/clube/escudo", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/atletas", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/atletas/" + ID_DO_ATLETA, null, TODOS),
        new Endpoint(HttpMethod.POST, "/api/v1/atletas", CORPO_ATLETA, GESTOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/atletas/" + ID_DO_ATLETA, CORPO_ATLETA, GESTOR),
        new Endpoint(HttpMethod.POST, "/api/v1/atletas/" + ID_DO_ATLETA + "/inativar", null, GESTOR),
        new Endpoint(HttpMethod.POST, "/api/v1/atletas/" + ID_DO_ATLETA + "/reativar", null, GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/atletas/" + ID_DO_ATLETA + "/contrato", null, GESTOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/atletas/" + ID_DO_ATLETA + "/contrato", CORPO_CONTRATO, GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/times", null, TODOS),
        new Endpoint(HttpMethod.POST, "/api/v1/times", CORPO_TIME, EDITORES_DO_CALENDARIO),
        new Endpoint(HttpMethod.GET, "/api/v1/competicoes", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/competicoes/" + ID_DA_COMPETICAO, null, TODOS),
        new Endpoint(HttpMethod.POST, "/api/v1/competicoes", CORPO_COMPETICAO, EDITORES_DO_CALENDARIO),
        new Endpoint(
                HttpMethod.PUT, "/api/v1/competicoes/" + ID_DA_COMPETICAO, CORPO_COMPETICAO, EDITORES_DO_CALENDARIO),
        new Endpoint(HttpMethod.GET, "/api/v1/partidas", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/partidas/" + ID_DA_PARTIDA, null, TODOS),
        new Endpoint(HttpMethod.POST, "/api/v1/partidas", CORPO_PARTIDA, EDITORES_DO_CALENDARIO),
        new Endpoint(HttpMethod.PUT, "/api/v1/partidas/" + ID_DA_PARTIDA, CORPO_PARTIDA, EDITORES_DO_CALENDARIO),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/partidas/" + ID_DA_PARTIDA + "/resultado",
                CORPO_RESULTADO,
                EDITORES_DO_CALENDARIO),
        new Endpoint(HttpMethod.GET, "/api/v1/disciplina", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/cartoes", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/atletas/" + ID_DO_ATLETA + "/cartoes", null, TODOS),
        // Só GESTOR e COMISSAO_TECNICA chegam a gravar: dois amarelos no mesmo atleta, aceitos.
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/cartoes",
                CORPO_CARTAO,
                EDITORES_DO_CALENDARIO),
        new Endpoint(HttpMethod.DELETE, "/api/v1/cartoes/" + CARTAO_NOVO, null, EDITORES_DO_CALENDARIO),
        new Endpoint(HttpMethod.GET, "/api/v1/indisponibilidades", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/lesoes", null, MEDICO),
        new Endpoint(HttpMethod.GET, "/api/v1/lesoes/" + ID_DA_LESAO, null, MEDICO),
        new Endpoint(HttpMethod.GET, "/api/v1/atletas/" + ID_DO_ATLETA + "/lesoes", null, MEDICO),
        new Endpoint(HttpMethod.POST, "/api/v1/atletas/" + ID_DO_ATLETA + "/lesoes", CORPO_LESAO, MEDICO),
        new Endpoint(HttpMethod.PUT, "/api/v1/lesoes/" + ID_DA_LESAO, CORPO_LESAO, MEDICO),
        new Endpoint(HttpMethod.PUT, "/api/v1/lesoes/" + ID_DA_LESAO + "/situacao", CORPO_SITUACAO_LESAO, MEDICO),
        new Endpoint(HttpMethod.POST, "/api/v1/lesoes/" + ID_DA_LESAO + "/tratamentos", CORPO_TRATAMENTO, MEDICO),
        new Endpoint(HttpMethod.PUT, "/api/v1/tratamentos/" + ID_DO_TRATAMENTO, CORPO_TRATAMENTO, MEDICO),
        new Endpoint(HttpMethod.GET, "/api/v1/acessos-dado-medico", null, AUDITORES_DO_DADO_MEDICO),
        new Endpoint(HttpMethod.GET, "/api/v1/atletas/" + ID_DO_ATLETA + "/dados-pessoais", null, GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/pedidos-do-titular", null, AUDITORES_DO_DADO_MEDICO),
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/atletas/" + ID_DO_ATLETA + "/pedidos-do-titular",
                "{\"tipo\":\"ACESSO\",\"recebidoEm\":\"{hoje}\"}",
                GESTOR),
        // Concluir um pedido precisa de um pedido aberto por chamada: perfis testados no PrivacidadeIT.
        new Endpoint(HttpMethod.GET, "/api/v1/formacoes", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/competicoes/" + ID_DA_LIGA + "/classificacao", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/competicoes/" + ID_DA_LIGA + "/cenario", null, TODOS),
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/competicoes/" + ID_DA_LIGA + "/cenario/explicacao?calendarioConferido=true",
                null,
                LEITORES_DO_ADVERSARIO),
        new Endpoint(HttpMethod.GET, "/api/v1/competicoes/" + ID_DA_COPA + "/chaves", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/competicoes/" + ID_DA_LIGA + "/times/{timeA}", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/competicoes/" + ID_DA_LIGA + "/regras-classificacao", null, TODOS),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/competicoes/" + ID_DA_LIGA + "/regras-classificacao",
                "{\"criterios\":[\"VITORIAS\"],\"zonas\":[{\"inicio\":1,\"fim\":2,\"nome\":\"Acesso\",\"cor\":\"PRINCIPAL\"}]}",
                EDITORES_DO_CALENDARIO),
        // Notificações são do próprio usuário (a leitura de uma notificação está no AlertasIT).
        new Endpoint(HttpMethod.GET, "/api/v1/notificacoes", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/notificacoes/resumo", null, TODOS),
        new Endpoint(HttpMethod.POST, "/api/v1/notificacoes/leitura", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/notificacoes/preferencias", null, TODOS),
        new Endpoint(HttpMethod.PUT, "/api/v1/notificacoes/preferencias", "{\"tipos\":[]}", TODOS),
        // Pedir e confirmar o WhatsApp (T031) dependem do código: perfis e fluxo no WhatsappIT.
        new Endpoint(HttpMethod.GET, "/api/v1/notificacoes/whatsapp", null, TODOS),
        new Endpoint(HttpMethod.DELETE, "/api/v1/notificacoes/whatsapp", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/alertas/whatsapp/uso", null, GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/alertas/regras", null, GESTOR),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/alertas/regras/RETORNO",
                "{\"prioridade\":\"INFORMATIVO\",\"destinatarios\":[\"MEDICO\",\"COMISSAO_TECNICA\"],\"ativa\":true}",
                GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/escalacao", null, TODOS),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/escalacao",
                CORPO_ESCALACAO,
                EDITORES_DO_CALENDARIO),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/escalacao/versao-do-jogo?versao=A",
                null,
                EDITORES_DO_CALENDARIO),
        new Endpoint(HttpMethod.GET, "/api/v1/fontes", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/clube-pela-fonte", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/clube-pela-fonte/equipes?nome=Fortaleza", null, LEITORES_DA_INGESTAO),
        new Endpoint(
                HttpMethod.GET,
                "/api/v1/clube-pela-fonte/campeonatos?equipeId=154&temporada=2024",
                null,
                LEITORES_DA_INGESTAO),
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/clube-pela-fonte",
                "{\"equipeId\":\"154\",\"equipe\":\"Fortaleza EC\",\"temporada\":2024,\"campeonatos\":[\"71\"]}",
                GESTOR),
        // Elenco da fonte (T036): o clube da matriz está ligado ao Fortaleza EC numa fonte da API-Football.
        new Endpoint(HttpMethod.GET, "/api/v1/clube-pela-fonte/elenco?temporada=2024", null, LEITORES_DA_INGESTAO),
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/clube-pela-fonte/elenco/9764/adicionar",
                "{\"temporada\":2024,\"posicao\":\"ZAGUEIRO\",\"dataNascimento\":\"1993-09-01\"}",
                GESTOR),
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/clube-pela-fonte/elenco/10186/ligar",
                "{\"temporada\":2024,\"atletaId\":\"" + ID_DO_ATLETA + "\"}",
                GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/fontes/conectores", null, LEITORES_DA_INGESTAO),
        // Adicionar fonte segue a regra do clube (T020); a matriz usa o padrão, GESTOR e ANALISTA.
        new Endpoint(HttpMethod.POST, "/api/v1/fontes", CORPO_FONTE, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/fontes/catalogo", null, TODOS),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/fontes/catalogo/quem-adiciona",
                "{\"quemAdiciona\":\"GESTOR_E_ANALISTA\"}",
                GESTOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/fontes/" + ID_DA_FONTE, CORPO_FONTE, GESTOR),
        new Endpoint(HttpMethod.GET, "/api/v1/coletas", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/carga/resumo" + PERIODO, null, RESUMO_DE_CARGA),
        new Endpoint(HttpMethod.GET, "/api/v1/atletas/" + ID_DO_ATLETA + "/carga" + PERIODO, null, PREPARACAO),
        new Endpoint(HttpMethod.POST, "/api/v1/cargas", CORPO_CARGA, PREPARACAO),
        new Endpoint(HttpMethod.DELETE, "/api/v1/cargas/" + CARGA_NOVA, null, PREPARACAO),
        // Importação de CSV (multipart): perfis testados no CargaIT.
        new Endpoint(HttpMethod.GET, "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/minutos", null, TODOS),
        // Sem escalação salva na partida: quem tem permissão recebe 409, os outros 403.
        new Endpoint(HttpMethod.GET, "/api/v1/fadiga", null, TODOS),
        new Endpoint(HttpMethod.GET, "/api/v1/fadiga/regras", null, RESUMO_DE_CARGA),
        new Endpoint(HttpMethod.PUT, "/api/v1/fadiga/regras", CORPO_REGRAS_DE_FADIGA, PREPARACAO),
        new Endpoint(HttpMethod.GET, "/api/v1/importacao/revisao", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/importacao/opcoes?tipo=TIME", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/importacao/coletas", null, LEITORES_DA_INGESTAO),
        // Ligar e ignorar um nome precisam de um nome pendente por chamada: perfis testados no ImportacaoIT.
        new Endpoint(HttpMethod.GET, "/api/v1/fatos", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/painel-de-fontes", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/divergencias-de-tabela", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/painel-de-fontes/historico", null, LEITORES_DA_INGESTAO),
        new Endpoint(HttpMethod.GET, "/api/v1/conflitos", null, LEITORES_DA_INGESTAO),
        new Endpoint(
                HttpMethod.PUT,
                "/api/v1/fontes/" + ID_DA_FONTE + "/situacao",
                "{\"ativa\":true}",
                LEITORES_DA_INGESTAO),
        // Reexecutar coleta e resolver conflito precisam de coleta e conflito próprios: perfis no PainelDeFontesIT.
        new Endpoint(HttpMethod.GET, "/api/v1/fatos/origens?item=" + ID_DA_PARTIDA_DO_CLUBE, null, TODOS),
        // Detalhe do fato precisa de um fato importado: perfis testados no FatosVerificadosIT.
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/dossies",
                null,
                LEITORES_DO_ADVERSARIO),
        new Endpoint(
                HttpMethod.GET,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/dossies",
                null,
                LEITORES_DO_ADVERSARIO),
        // Ler uma versão do dossiê precisa de um dossiê gerado: perfis testados no DossieDoAdversarioIT.
        new Endpoint(
                HttpMethod.POST,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/relatorios",
                null,
                LEITORES_DO_ADVERSARIO),
        new Endpoint(
                HttpMethod.GET,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/relatorios",
                null,
                LEITORES_DO_ADVERSARIO),
        // Padrão do clube; a comissão pode liberar outros perfis (T028).
        new Endpoint(
                HttpMethod.GET,
                "/api/v1/partidas/" + ID_DA_PARTIDA_DO_CLUBE + "/escalacao-provavel",
                null,
                LEITORES_DO_ADVERSARIO),
        // Ler uma versão do relatório, as fontes, as mudanças e os descartes (T030) precisa de um relatório
        // gerado e depende da regra do clube (T028): perfis no RelatorioDoAdversarioIT, que também cobre quem
        // descarta e desfaz.
        new Endpoint(HttpMethod.GET, "/api/v1/relatorios/acesso", null, GESTOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/relatorios/acesso", "{\"perfisLiberados\":[]}", GESTOR),
    };

    @Autowired
    MockMvc mvc;

    @Autowired
    Cenario cenario;

    private final Map<Perfil, Usuario> usuarios = new EnumMap<>(Perfil.class);
    private Atleta atleta;
    private Competicao competicao;
    private Competicao liga;
    private Competicao copa;
    private Partida partida;
    private Time timeA;
    private Time timeB;
    private Clube clube;
    private Partida partidaDoClube;
    private Lesao lesao;
    private Tratamento tratamento;
    private String titulares;

    @Autowired
    Tratamentos tratamentos;

    @Autowired
    Escudos escudos;

    @Autowired
    FontesDeDados fontes;

    private FonteDados fonte;

    @Autowired
    Equivalencias equivalencias;

    @Autowired
    CargasDeTreino cargas;

    @Autowired
    SegundosFatores fatores;

    private int cargasCriadas;

    @BeforeAll
    void criarUmUsuarioPorPerfilNoMesmoClube() {
        clube = cenario.novoClube();
        for (Perfil perfil : Perfil.values()) {
            usuarios.put(perfil, cenario.novoUsuario(clube.id(), perfil));
        }
        cenario.noClube(clube.id(), () -> {
            escudos.salvar(new Escudo(clube.id(), CaixaDeImagens.PNG, Escudo.TipoDeImagem.PNG, Instant.now()));
            return null;
        });
        atleta = cenario.novoAtleta(clube.id(), "Atleta da Matriz", Posicao.GOLEIRO);
        cenario.novoContrato(atleta, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31));
        timeA = cenario.novoTime();
        timeB = cenario.novoTime();
        competicao = cenario.novaCompeticao(clube.id());
        liga = cenario.novaCompeticao(clube.id());
        copa = cenario.novaCompeticao(clube.id(), TipoCompeticao.MATA_MATA);
        partida = cenario.novaPartida(competicao, 1, Instant.parse("2027-04-18T19:00:00Z"), timeA.id(), timeB.id());
        partidaDoClube = cenario.resultado(
                cenario.novaPartida(competicao, 2, Instant.parse("2027-04-25T19:00:00Z"), clube.timeId(), timeA.id()),
                SituacaoPartida.EM_ANDAMENTO,
                new Placar(0, 0));
        // O cenário da tabela (T033) precisa do clube na competição.
        cenario.novaPartida(liga, 1, Instant.parse("2027-05-02T19:00:00Z"), clube.timeId(), timeA.id());
        Atleta lesionado = cenario.novoAtleta(clube.id(), "Atleta Lesionado", Posicao.ZAGUEIRO);
        lesao = cenario.novaLesao(lesionado, "Lesão da matriz");
        tratamento = cenario.noClube(
                clube.id(),
                () -> tratamentos.salvar(Tratamento.iniciar(lesao, "Fisioterapia", lesao.data(), null, "Dra. Matriz")));
        fonte = cenario.noClube(
                clube.id(),
                () -> fontes.salvar(new FonteDados(
                        UUID.randomUUID(),
                        clube.id(),
                        "Fonte da matriz",
                        TipoDeFonte.OFICIAL,
                        null,
                        ConectorProgramavel.CODIGO,
                        BigDecimal.ONE,
                        ModoDeUso.ALIMENTA_RELATORIO,
                        false,
                        List.of(Duration.ofHours(24)))));
        // Clube vinculado ao Fortaleza EC (154) numa fonte da API-Football, para o elenco da fonte (T036).
        cenario.noClube(clube.id(), () -> {
            FonteDados daApi = fontes.salvar(new FonteDados(
                    UUID.randomUUID(),
                    clube.id(),
                    "API-Football da matriz",
                    TipoDeFonte.API_ESPORTIVA,
                    API.url() + "/fixtures?league=71&season=2023",
                    "api-football",
                    BigDecimal.ONE,
                    ModoDeUso.ALIMENTA_RELATORIO,
                    false,
                    List.of(Duration.ofHours(24))));
            Instant agora = Instant.now();
            return equivalencias.salvar(new Equivalencia(
                    UUID.randomUUID(),
                    clube.id(),
                    daApi.id(),
                    TipoDeEntidade.TIME,
                    "154",
                    "Fortaleza EC",
                    clube.timeId(),
                    SituacaoDaEquivalencia.LIGADA,
                    List.of(),
                    false,
                    agora,
                    agora,
                    usuarios.get(Perfil.GESTOR).id()));
        });
        titulares = java.util.stream.IntStream.range(0, 11)
                .mapToObj(i -> "\""
                        + cenario.novoAtleta(clube.id(), "Titular " + i, Posicao.MEIO_CAMPO)
                                .id() + "\"")
                .collect(java.util.stream.Collectors.joining(","));
    }

    Stream<Arguments> matriz() {
        return Stream.of(ENDPOINTS)
                .flatMap(e -> Stream.of(Perfil.values())
                        .map(p -> Arguments.of(e, p, e.permitidos().contains(p))));
    }

    @ParameterizedTest(name = "{1} em {0} -> permitido={2}")
    @MethodSource("matriz")
    void perfilPorEndpoint(Endpoint endpoint, Perfil perfil, boolean permitido) throws Exception {
        var resultado = mvc.perform(requisicao(endpoint).header("Authorization", bearer(mvc, usuarios.get(perfil))));
        if (permitido) {
            resultado.andExpect(status().is2xxSuccessful());
        } else {
            resultado
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.title").value("Acesso negado"));
        }
    }

    Stream<Endpoint> endpoints() {
        return Stream.of(ENDPOINTS);
    }

    @ParameterizedTest(name = "sem token em {0} -> 401")
    @MethodSource("endpoints")
    void semTokenDevolve401(Endpoint endpoint) throws Exception {
        mvc.perform(requisicao(endpoint))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void listaDeUsuariosEhPaginada() throws Exception {
        UUID outroClube = cenario.novoClube().id();
        cenario.novoUsuario(outroClube, Perfil.MEDICO);
        cenario.novoUsuario(outroClube, Perfil.ANALISTA);
        String token = bearer(mvc, cenario.novoUsuario(outroClube, Perfil.GESTOR));
        mvc.perform(request(HttpMethod.GET, "/api/v1/usuarios?pagina=0&tamanho=2")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tamanho").value(2))
                .andExpect(jsonPath("$.totalItens").value(3))
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[0].senhaHash").doesNotExist());
        mvc.perform(request(HttpMethod.GET, "/api/v1/usuarios?tamanho=1000").header("Authorization", token))
                .andExpect(status().isBadRequest());
    }

    private Usuario convidado() {
        return cenario.salvar(Usuario.convidado(
                clube.id(), "Convidado", UUID.randomUUID() + "@teste.dev", "{noop}aleatoria", Perfil.ANALISTA));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder requisicao(Endpoint e) {
        String caminho = e.caminho()
                .replace(ID_DO_GESTOR, usuarios.get(Perfil.GESTOR).id().toString())
                .replace(ID_DO_ATLETA, atleta.id().toString())
                .replace(ID_DA_COMPETICAO, competicao.id().toString())
                .replace(ID_DA_LIGA, liga.id().toString())
                .replace(ID_DA_COPA, copa.id().toString())
                .replace("{timeA}", timeA.id().toString())
                .replace(ID_DA_PARTIDA_DO_CLUBE, partidaDoClube.id().toString())
                .replace(ID_DA_PARTIDA, partida.id().toString())
                .replace(ID_DA_LESAO, lesao.id().toString())
                .replace(ID_DO_TRATAMENTO, tratamento.id().toString())
                .replace(ID_DA_FONTE, fonte.id().toString());
        if (caminho.contains("{convidado}")) {
            caminho = caminho.replace("{convidado}", convidado().id().toString());
        }
        if (caminho.contains("{inativo}")) {
            caminho = caminho.replace(
                    "{inativo}",
                    cenario.salvar(cenario.novoUsuario(clube.id(), Perfil.ANALISTA)
                                    .desativado())
                            .id()
                            .toString());
        }
        if (caminho.contains("{comDuasEtapas}")) {
            UUID id = cenario.novoUsuario(clube.id(), Perfil.ANALISTA).id();
            cenario.noClube(clube.id(), () -> {
                fatores.iniciar(id, CodigoTemporario.novoSegredo(), Instant.now());
                return fatores.ativar(id, 1, Instant.now());
            });
            caminho = caminho.replace("{comDuasEtapas}", id.toString());
        }
        if (caminho.contains("{aDesativar}")) {
            caminho = caminho.replace(
                    "{aDesativar}",
                    cenario.novoUsuario(clube.id(), Perfil.ANALISTA).id().toString());
        }
        if (caminho.contains(CARTAO_NOVO)) {
            Atleta outro = cenario.novoAtleta(clube.id(), "Atleta do Cartão", Posicao.ZAGUEIRO);
            caminho = caminho.replace(
                    CARTAO_NOVO,
                    cenario.novoCartao(partidaDoClube, outro, TipoCartao.AMARELO)
                            .id()
                            .toString());
        }
        if (caminho.contains(CARGA_NOVA)) {
            caminho = caminho.replace(
                    CARGA_NOVA,
                    cenario.noClube(
                                    clube.id(),
                                    () -> cargas.salvar(new CargaTreino(
                                            UUID.randomUUID(),
                                            clube.id(),
                                            atleta.id(),
                                            LocalDate.of(2026, 1, 1).plusDays(cargasCriadas++),
                                            1,
                                            60,
                                            BigDecimal.TEN,
                                            null,
                                            OrigemDaCarga.MANUAL)))
                            .id()
                            .toString());
        }
        var req = request(e.metodo(), caminho);
        if (e.corpo() == null) {
            return req;
        }
        String corpo = e.corpo()
                .replace(UNICO, UUID.randomUUID().toString())
                .replace(ID_DO_ATLETA, atleta.id().toString())
                .replace(ID_DA_COMPETICAO, competicao.id().toString())
                .replace("{timeA}", timeA.id().toString())
                .replace("{timeB}", timeB.id().toString())
                .replace("{titulares}", titulares)
                .replace("{hoje}", LocalDate.now(Calendario.FUSO).toString());
        return req.contentType(MediaType.APPLICATION_JSON).content(corpo);
    }
}
