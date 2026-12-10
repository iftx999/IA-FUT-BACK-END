package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.calendario.dominio.Classificacao.Jogo;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Linha;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Mando;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Pontuacao;
import br.com.gestaofutebol.calendario.dominio.Classificacao.Resultado;
import br.com.gestaofutebol.calendario.dominio.FaixaDePosicoes.Metodo;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.IntPredicate;

/**
 * Motor dos cenários da tabela (T033, {@code docs/11-cenarios-da-tabela.md}). Responde a melhor e a pior
 * posição final que ainda cabem para um time, considerando qualquer resultado e qualquer placar nos jogos que
 * faltam. Não há probabilidade nem sorteio: a mesma entrada dá sempre a mesma saída.
 *
 * <p>Como funciona, em cada sentido (melhor e pior caso):
 *
 * <ol>
 *   <li>os jogos livres do time são todos vencidos (melhor) ou perdidos (pior): mais pontos para ele nunca
 *       pioram a posição;
 *   <li>os jogos dos outros são distribuídos por busca com retrocesso;
 *   <li>cada resposta encontrada é conferida na {@link Classificacao} real, com placares de verdade;
 *   <li>a resposta só é tida como provada se a busca terminou. Empate que sobra depois de todos os critérios
 *       não garante nem elimina ninguém.
 * </ol>
 */
public final class SimulacaoDaTabela {

    /** Jogo que ainda não terminou. */
    public record JogoRestante(UUID partidaId, int rodada, Instant dataHora, UUID mandanteId, UUID visitanteId) {
        boolean envolve(UUID time) {
            return mandanteId.equals(time) || visitanteId.equals(time);
        }
    }

    /**
     * Totais do time que dão certeza sobre uma meta. São limites seguros: pode existir caso em que menos
     * pontos bastem.
     *
     * @param semChanceAbaixoDe com menos que isso a meta é impossível; vazio se não há esse piso
     * @param garantemAPartirDe com isso ou mais a meta está garantida; vazio se nem vencendo tudo há garantia
     */
    public record Pontos(Optional<Integer> semChanceAbaixoDe, Optional<Integer> garantemAPartirDe) {}

    /** Com até 10 jogos que importam (59.049 combinações), testa tudo. */
    static final int JOGOS_PARA_ENUMERAR = 10;

    /** Com até 5 jogos do time (243 combinações), os pontos saem de cada combinação dele. */
    static final int JOGOS_DO_TIME_PARA_COMBINAR = 5;

    private static final int MAXIMO_DE_CONFERENCIAS = 200;

    /** Placar "de quantos gols for preciso": saldo não tem limite matemático. */
    private static final int GOLEADA = 1_000;

    private static final int INFINITO = 1_000_000;

    private static final int PENDENTE = 0;
    private static final int MANDANTE = 1;
    private static final int EMPATE = 2;
    private static final int VISITANTE = 3;

    private final UUID timeDoClube;
    private final int clube;
    private final List<UUID> times;
    private final List<Jogo> encerrados;
    private final List<JogoRestante> restantes;
    private final List<JogoRestante> restantesDoClube;
    private final Pontuacao pontuacao;
    private final List<CriterioDeDesempate> criterios;
    private final Classificacao classificacao;
    private final int maximoDePassos;

    private final int[] casa;
    private final int[] fora;
    private final int[] pontosAtuais;
    /** Por critério de valor fixo: [critério][time] com o que já está jogado. */
    private final int[][] valoresAtuais;

    public SimulacaoDaTabela(
            UUID timeDoClube,
            Collection<UUID> times,
            List<Jogo> encerrados,
            List<JogoRestante> restantes,
            Pontuacao pontuacao,
            List<CriterioDeDesempate> criterios,
            int maximoDePassos) {
        Set<UUID> todos = new LinkedHashSet<>(times);
        this.times = List.copyOf(todos);
        this.timeDoClube = timeDoClube;
        this.clube = this.times.indexOf(timeDoClube);
        if (clube < 0) {
            throw new IllegalArgumentException("o time não está na competição");
        }
        if (maximoDePassos < 1) {
            throw new IllegalArgumentException("o limite de passos precisa ser positivo");
        }
        this.encerrados = List.copyOf(encerrados);
        this.restantes = List.copyOf(restantes);
        this.restantesDoClube =
                restantes.stream().filter(j -> j.envolve(timeDoClube)).toList();
        this.pontuacao = pontuacao;
        this.criterios = List.copyOf(criterios);
        this.classificacao = new Classificacao(pontuacao);
        this.maximoDePassos = maximoDePassos;
        Map<UUID, Integer> indice = new HashMap<>();
        for (int i = 0; i < this.times.size(); i++) {
            indice.put(this.times.get(i), i);
        }
        this.casa = restantes.stream().mapToInt(j -> indice.get(j.mandanteId())).toArray();
        this.fora =
                restantes.stream().mapToInt(j -> indice.get(j.visitanteId())).toArray();
        this.pontosAtuais = new int[this.times.size()];
        this.valoresAtuais = new int[CriterioDeDesempate.values().length][this.times.size()];
        for (Jogo j : encerrados) {
            somarEncerrado(indice.get(j.mandanteId()), j.golsMandante(), j.golsVisitante(), false);
            somarEncerrado(indice.get(j.visitanteId()), j.golsVisitante(), j.golsMandante(), true);
        }
    }

    private void somarEncerrado(int time, int pro, int contra, boolean visitante) {
        pontosAtuais[time] += pro > contra ? pontuacao.vitoria() : pro == contra ? pontuacao.empate() : 0;
        int vitoria = pro > contra ? 1 : 0;
        valoresAtuais[CriterioDeDesempate.VITORIAS.ordinal()][time] += vitoria;
        valoresAtuais[CriterioDeDesempate.SALDO_DE_GOLS.ordinal()][time] += pro - contra;
        valoresAtuais[CriterioDeDesempate.GOLS_PRO.ordinal()][time] += pro;
        valoresAtuais[CriterioDeDesempate.MENOS_GOLS_CONTRA.ordinal()][time] -= contra;
        if (visitante) {
            valoresAtuais[CriterioDeDesempate.VITORIAS_COMO_VISITANTE.ordinal()][time] += vitoria;
            valoresAtuais[CriterioDeDesempate.GOLS_PRO_COMO_VISITANTE.ordinal()][time] += pro;
        }
    }

    /** Jogos do time que faltam, na ordem em que foram informados. */
    public List<JogoRestante> restantesDoClube() {
        return restantesDoClube;
    }

    public int pontosDoClube() {
        return pontosAtuais[clube];
    }

    public int pontosMaximos() {
        return pontosDoClube() + restantesDoClube.size() * pontuacao.vitoria();
    }

    /** @param fixos resultado suposto (do ponto de vista do time) em alguns dos jogos dele */
    public FaixaDePosicoes faixa(Map<UUID, Resultado> fixos) {
        return faixa(fixos, maximoDePassos);
    }

    private FaixaDePosicoes faixa(Map<UUID, Resultado> fixos, int passos) {
        Busca melhor = new Busca(true, fixos, passos);
        Busca pior = new Busca(false, fixos, passos);
        melhor.rodar();
        pior.rodar();
        Metodo metodo = melhor.interrompida || pior.interrompida
                ? Metodo.BUSCA_INTERROMPIDA
                : melhor.enumera || pior.enumera ? Metodo.ENUMERACAO : Metodo.BUSCA;
        return new FaixaDePosicoes(
                melhor.provado() + 1,
                Math.min(melhor.encontrado, pior.encontrado) + 1,
                Math.max(melhor.encontrado, pior.encontrado) + 1,
                pior.provado() + 1,
                metodo);
    }

    /** Pontos que eliminam e que garantem terminar na posição {@code limite} ou melhor, para cada limite. */
    public Map<Integer, Pontos> pontosPara(Collection<Integer> limites) {
        Map<Integer, Pontos> resposta = new HashMap<>();
        boolean combina = restantesDoClube.size() <= JOGOS_DO_TIME_PARA_COMBINAR;
        List<Combinacao> combinacoes = combina ? combinacoes() : List.of();
        List<Integer> totais = totaisPossiveis();
        Optional<FaixaDePosicoes> vencendoTudo =
                combina || limites.isEmpty() ? Optional.empty() : Optional.of(faixa(vitoriaEmTudo()));
        for (int limite : limites) {
            IntPredicate garante;
            IntPredicate elimina;
            if (combina) {
                garante = t -> combinacoes.stream()
                        .filter(c -> c.pontos() == t)
                        .allMatch(c -> c.faixa().piorProvada() <= limite);
                elimina = t -> combinacoes.stream()
                        .filter(c -> c.pontos() == t)
                        .allMatch(c -> c.faixa().melhorProvada() > limite);
            } else {
                garante = t -> rivaisNoMaximoCom(t) < limite
                        || (t == pontosMaximos() && vencendoTudo.orElseThrow().piorProvada() <= limite);
                elimina = t -> rivaisNoMinimoAcimaDe(t) >= limite;
            }
            Optional<Integer> garantem = Optional.empty();
            for (int i = totais.size() - 1; i >= 0 && garante.test(totais.get(i)); i--) {
                garantem = Optional.of(totais.get(i));
            }
            int i = 0;
            while (i < totais.size() && elimina.test(totais.get(i))) {
                i++;
            }
            Optional<Integer> minimo = i == 0 || i == totais.size() ? Optional.empty() : Optional.of(totais.get(i));
            resposta.put(limite, new Pontos(minimo, garantem));
        }
        return resposta;
    }

    private record Combinacao(int pontos, FaixaDePosicoes faixa) {}

    private List<Combinacao> combinacoes() {
        List<Combinacao> todas = new ArrayList<>();
        int total = (int) Math.pow(3, restantesDoClube.size());
        for (int n = 0; n < total; n++) {
            Map<UUID, Resultado> fixos = new HashMap<>();
            int pontos = pontosDoClube();
            int resto = n;
            for (JogoRestante j : restantesDoClube) {
                Resultado r = Resultado.values()[resto % 3];
                resto /= 3;
                pontos += pontuacao.de(r);
                fixos.put(j.partidaId(), r);
            }
            todas.add(new Combinacao(pontos, faixa(fixos, Math.max(1, maximoDePassos / 10))));
        }
        return todas;
    }

    private List<Integer> totaisPossiveis() {
        Set<Integer> totais = new TreeSet<>();
        int n = restantesDoClube.size();
        for (int v = 0; v <= n; v++) {
            for (int e = 0; e + v <= n; e++) {
                totais.add(pontosDoClube() + v * pontuacao.vitoria() + e * pontuacao.empate());
            }
        }
        return List.copyOf(totais);
    }

    private Map<UUID, Resultado> vitoriaEmTudo() {
        Map<UUID, Resultado> fixos = new HashMap<>();
        restantesDoClube.forEach(j -> fixos.put(j.partidaId(), Resultado.VITORIA));
        return fixos;
    }

    /** Teto de rivais com {@code pontos} ou mais, mesmo que todos vençam o time. */
    private int rivaisNoMaximoCom(int pontos) {
        Busca b = new Busca(false, Map.of(), maximoDePassos);
        b.soPorPontos(pontos);
        b.rodar();
        return b.provado();
    }

    /** Piso de rivais com mais que {@code pontos}, mesmo que todos percam para o time. */
    private int rivaisNoMinimoAcimaDe(int pontos) {
        Busca b = new Busca(true, Map.of(), maximoDePassos);
        b.soPorPontos(pontos);
        b.rodar();
        return b.provado();
    }

    /**
     * Uma busca: o menor (melhor caso) ou o maior (pior caso) número de times na frente.
     *
     * <p>Time "resolvido" é o que já passou do time do clube ou não o alcança mais. Os jogos dele podem ser
     * decididos sem testar as três opções, sempre a favor do sentido da busca. Isso só vale se o confronto
     * direto não interfere; com poucos jogos e esse critério, tudo é enumerado.
     */
    private final class Busca {
        private final boolean melhorCaso;
        private final int passosMaximos;
        private final int[] resultado = new int[restantes.size()];
        private final int[] pontos = pontosAtuais.clone();
        private final int[] faltam = new int[times.size()];
        private boolean enumera;
        private boolean porPontos;
        private int alvo;
        private int limiteDaRaiz;
        private int encontrado;
        private int melhorFolha;
        private int passos;
        private int conferencias;
        private boolean interrompida;
        private boolean chegouAoFim;

        Busca(boolean melhorCaso, Map<UUID, Resultado> fixos, int passosMaximos) {
            this.melhorCaso = melhorCaso;
            this.passosMaximos = passosMaximos;
            for (int g = 0; g < resultado.length; g++) {
                faltam[casa[g]]++;
                faltam[fora[g]]++;
            }
            for (int g = 0; g < resultado.length; g++) {
                if (casa[g] == clube || fora[g] == clube) {
                    Resultado r = fixos.getOrDefault(
                            restantes.get(g).partidaId(), melhorCaso ? Resultado.VITORIA : Resultado.DERROTA);
                    boolean mandante = casa[g] == clube;
                    aplicar(
                            g,
                            r == Resultado.EMPATE
                                    ? EMPATE
                                    : (r == Resultado.VITORIA) == mandante ? MANDANTE : VISITANTE);
                }
            }
            alvo = pontos[clube];
            this.enumera = criterios.contains(CriterioDeDesempate.CONFRONTO_DIRETO)
                    && jogosQueImportam() <= JOGOS_PARA_ENUMERAR;
        }

        /** Só conta pontos: empate em pontos fica do lado pessimista de cada sentido. */
        void soPorPontos(int pontosDoTime) {
            porPontos = true;
            enumera = false;
            alvo = pontosDoTime;
        }

        private int jogosQueImportam() {
            int n = 0;
            for (int g = 0; g < resultado.length; g++) {
                if (resultado[g] == PENDENTE && (!resolvido(casa[g]) || !resolvido(fora[g]))) {
                    n++;
                }
            }
            return n;
        }

        void rodar() {
            limiteDaRaiz = limite();
            encontrado = melhorCaso ? times.size() - 1 : 0;
            melhorFolha = encontrado;
            explorar();
        }

        /** Número de times à frente que ninguém consegue melhorar (ou piorar). */
        int provado() {
            return interrompida
                    ? limiteDaRaiz
                    : melhorCaso ? Math.min(encontrado, melhorFolha) : Math.max(encontrado, melhorFolha);
        }

        private boolean superaEncontrado(int valor) {
            return melhorCaso ? valor < encontrado : valor > encontrado;
        }

        private int limite() {
            int n = 0;
            for (int t = 0; t < pontos.length; t++) {
                if (t != clube && (melhorCaso ? pontos[t] > alvo : maximo(t) >= alvo)) {
                    n++;
                }
            }
            return n;
        }

        private int maximo(int t) {
            return pontos[t] + faltam[t] * pontuacao.vitoria();
        }

        private boolean resolvido(int t) {
            return pontos[t] > alvo || maximo(t) < alvo;
        }

        private void explorar() {
            if (interrompida || !superaEncontrado(limite())) {
                return;
            }
            // A primeira descida sempre vai até o fim: sem ela não haveria exemplo para mostrar.
            if (++passos > passosMaximos && chegouAoFim) {
                interrompida = true;
                return;
            }
            int g = escolherJogo();
            if (g < 0) {
                folha();
                return;
            }
            for (int r : opcoes(g)) {
                aplicar(g, r);
                explorar();
                desfazer(g);
                if (interrompida || encontrado == limiteDaRaiz) {
                    return;
                }
            }
        }

        private int escolherJogo() {
            int escolhido = -1;
            int menorFolga = Integer.MAX_VALUE;
            for (int g = 0; g < resultado.length; g++) {
                if (resultado[g] != PENDENTE) {
                    continue;
                }
                boolean ca = resolvido(casa[g]);
                boolean fo = resolvido(fora[g]);
                if (enumera ? ca && fo : ca || fo) {
                    return g;
                }
                int folga = Math.min(folga(casa[g]), folga(fora[g]));
                if (folga < menorFolga) {
                    menorFolga = folga;
                    escolhido = g;
                }
            }
            return escolhido;
        }

        /** Melhor caso: quanto o time ainda pode somar sem passar. Pior caso: quanto pode perder e ainda chegar. */
        private int folga(int t) {
            return melhorCaso ? alvo - pontos[t] - faltam[t] : maximo(t) - alvo;
        }

        private int[] opcoes(int g) {
            boolean ca = resolvido(casa[g]);
            boolean fo = resolvido(fora[g]);
            if (enumera ? ca && fo : ca || fo) {
                // O time resolvido vence no melhor caso (tira pontos do rival) e perde no pior.
                return new int[] {ca == melhorCaso ? MANDANTE : VISITANTE};
            }
            boolean mandanteAperta = folga(casa[g]) <= folga(fora[g]);
            boolean mandantePrimeiro = mandanteAperta != melhorCaso;
            return mandantePrimeiro ? new int[] {MANDANTE, EMPATE, VISITANTE} : new int[] {VISITANTE, EMPATE, MANDANTE};
        }

        private void aplicar(int g, int r) {
            resultado[g] = r;
            pontos[casa[g]] += pontosDoLado(r, MANDANTE);
            pontos[fora[g]] += pontosDoLado(r, VISITANTE);
            faltam[casa[g]]--;
            faltam[fora[g]]--;
        }

        private void desfazer(int g) {
            int r = resultado[g];
            resultado[g] = PENDENTE;
            pontos[casa[g]] -= pontosDoLado(r, MANDANTE);
            pontos[fora[g]] -= pontosDoLado(r, VISITANTE);
            faltam[casa[g]]++;
            faltam[fora[g]]++;
        }

        private int pontosDoLado(int r, int lado) {
            return r == EMPATE ? pontuacao.empate() : r == lado ? pontuacao.vitoria() : 0;
        }

        private void folha() {
            chegouAoFim = true;
            int aFrente = 0;
            List<Integer> empatados = new ArrayList<>();
            for (int t = 0; t < pontos.length; t++) {
                if (t == clube) {
                    continue;
                }
                if (pontos[t] > alvo) {
                    aFrente++;
                } else if (pontos[t] == alvo) {
                    empatados.add(t);
                }
            }
            if (porPontos) {
                int valor = melhorCaso ? aFrente : aFrente + empatados.size();
                if (superaEncontrado(valor)) {
                    encontrado = valor;
                }
                return;
            }
            int possivel = aFrente + (empatados.isEmpty() ? 0 : aFrenteNoEmpate(empatados));
            if (!superaEncontrado(possivel)) {
                return;
            }
            melhorFolha = melhorCaso ? Math.min(melhorFolha, possivel) : Math.max(melhorFolha, possivel);
            if (++conferencias > MAXIMO_DE_CONFERENCIAS) {
                interrompida = true;
                return;
            }
            conferir(possivel, empatados);
        }

        /** Quantos dos empatados em pontos podem (ou precisam) ficar na frente, pelos critérios em ordem. */
        private int aFrenteNoEmpate(List<Integer> empatados) {
            int[][] menor = new int[CriterioDeDesempate.values().length][];
            int[][] maior = new int[CriterioDeDesempate.values().length][];
            faixasDosCriterios(menor, maior);
            List<Integer> grupo = new ArrayList<>(empatados);
            int aFrente = 0;
            for (int c = 0; c < criterios.size() && !grupo.isEmpty(); c++) {
                CriterioDeDesempate criterio = criterios.get(c);
                int[] min;
                int[] max;
                if (criterio == CriterioDeDesempate.CONFRONTO_DIRETO) {
                    if (!enumera) {
                        break;
                    }
                    min = confrontoDireto(grupo);
                    max = min;
                } else {
                    min = menor[criterio.ordinal()];
                    max = maior[criterio.ordinal()];
                }
                if (min[clube] != max[clube] || grupo.stream().anyMatch(t -> min[t] != max[t])) {
                    return aFrente + umAUm(grupo, c, menor, maior);
                }
                int doClube = min[clube];
                aFrente += (int) grupo.stream().filter(t -> min[t] > doClube).count();
                grupo.removeIf(t -> min[t] != doClube);
            }
            return melhorCaso ? aFrente : aFrente + grupo.size();
        }

        /** O placar ainda é livre: compara cada rival com o time no caso mais favorável ao sentido da busca. */
        private int umAUm(List<Integer> grupo, int aPartirDe, int[][] menor, int[][] maior) {
            int aFrente = 0;
            for (int t : grupo) {
                if (podeFicarNaFrente(t, aPartirDe, menor, maior)) {
                    aFrente++;
                }
            }
            return aFrente;
        }

        private boolean podeFicarNaFrente(int t, int aPartirDe, int[][] menor, int[][] maior) {
            for (int c = aPartirDe; c < criterios.size(); c++) {
                CriterioDeDesempate criterio = criterios.get(c);
                if (criterio == CriterioDeDesempate.CONFRONTO_DIRETO) {
                    return !melhorCaso;
                }
                int i = criterio.ordinal();
                int diferenca = melhorCaso ? menor[i][t] - maior[i][clube] : maior[i][t] - menor[i][clube];
                if (diferenca != 0) {
                    return diferenca > 0;
                }
            }
            return !melhorCaso;
        }

        private int[] confrontoDireto(List<Integer> grupo) {
            int[] valor = new int[times.size()];
            boolean[] noGrupo = new boolean[times.size()];
            grupo.forEach(t -> noGrupo[t] = true);
            noGrupo[clube] = true;
            for (Jogo j : encerrados) {
                int m = times.indexOf(j.mandanteId());
                int v = times.indexOf(j.visitanteId());
                if (noGrupo[m] && noGrupo[v]) {
                    valor[m] += pontuacao.de(j.resultadoDe(j.mandanteId()));
                    valor[v] += pontuacao.de(j.resultadoDe(j.visitanteId()));
                }
            }
            for (int g = 0; g < resultado.length; g++) {
                if (noGrupo[casa[g]] && noGrupo[fora[g]]) {
                    valor[casa[g]] += pontosDoLado(resultado[g], MANDANTE);
                    valor[fora[g]] += pontosDoLado(resultado[g], VISITANTE);
                }
            }
            return valor;
        }

        /** Menor e maior valor de cada critério, com os resultados escolhidos e o placar livre. */
        private void faixasDosCriterios(int[][] menor, int[][] maior) {
            for (int c = 0; c < valoresAtuais.length; c++) {
                menor[c] = valoresAtuais[c].clone();
                maior[c] = valoresAtuais[c].clone();
            }
            for (int g = 0; g < resultado.length; g++) {
                somarFaixa(menor, maior, casa[g], resultado[g] == MANDANTE, resultado[g] == EMPATE, false);
                somarFaixa(menor, maior, fora[g], resultado[g] == VISITANTE, resultado[g] == EMPATE, true);
            }
        }

        private void somarFaixa(
                int[][] menor, int[][] maior, int t, boolean venceu, boolean empatou, boolean visitante) {
            int vitoria = venceu ? 1 : 0;
            int vitorias = CriterioDeDesempate.VITORIAS.ordinal();
            menor[vitorias][t] += vitoria;
            maior[vitorias][t] += vitoria;
            if (!empatou) {
                int saldo = CriterioDeDesempate.SALDO_DE_GOLS.ordinal();
                menor[saldo][t] += venceu ? 1 : -INFINITO;
                maior[saldo][t] += venceu ? INFINITO : -1;
            }
            int pro = CriterioDeDesempate.GOLS_PRO.ordinal();
            menor[pro][t] += vitoria;
            maior[pro][t] += INFINITO;
            int contra = CriterioDeDesempate.MENOS_GOLS_CONTRA.ordinal();
            menor[contra][t] -= INFINITO;
            maior[contra][t] -= venceu || empatou ? 0 : 1;
            if (visitante) {
                int vitoriasFora = CriterioDeDesempate.VITORIAS_COMO_VISITANTE.ordinal();
                menor[vitoriasFora][t] += vitoria;
                maior[vitoriasFora][t] += vitoria;
                int proFora = CriterioDeDesempate.GOLS_PRO_COMO_VISITANTE.ordinal();
                menor[proFora][t] += vitoria;
                maior[proFora][t] += INFINITO;
            }
        }

        /** Monta placares para os resultados escolhidos e confere a posição na tabela de verdade. */
        private void conferir(int possivel, List<Integer> empatados) {
            boolean[] empatado = new boolean[times.size()];
            empatados.forEach(t -> empatado[t] = true);
            // Empate que sobra de todos os critérios é decidido por nome: a favor do sentido da busca.
            Map<UUID, String> nomes = new HashMap<>();
            times.forEach(t -> nomes.put(t, "m"));
            nomes.put(timeDoClube, melhorCaso ? "a" : "z");
            for (int modelo = 0; modelo < 8; modelo++) {
                List<Jogo> jogos = new ArrayList<>(encerrados);
                for (int g = 0; g < resultado.length; g++) {
                    jogos.add(comPlacar(g, empatado, modelo));
                }
                int posicao =
                        classificacao.calcular(times, jogos, Mando.GERAL, Optional.empty(), criterios, nomes).stream()
                                .filter(l -> l.timeId().equals(timeDoClube))
                                .mapToInt(Linha::posicao)
                                .findFirst()
                                .orElseThrow();
                if (superaEncontrado(posicao - 1)) {
                    encontrado = posicao - 1;
                }
                if (posicao - 1 == possivel) {
                    return;
                }
            }
        }

        private Jogo comPlacar(int g, boolean[] empatado, int modelo) {
            JogoRestante j = restantes.get(g);
            boolean doClube = casa[g] == clube || fora[g] == clube;
            int base = (modelo & (doClube ? 1 : 2)) == 0 ? 0 : GOLEADA;
            if (resultado[g] == EMPATE) {
                return new Jogo(j.partidaId(), j.rodada(), j.dataHora(), j.mandanteId(), j.visitanteId(), base, base);
            }
            int vencedor = resultado[g] == MANDANTE ? casa[g] : fora[g];
            int perdedor = resultado[g] == MANDANTE ? fora[g] : casa[g];
            boolean goleia;
            if (doClube) {
                base = 0;
                goleia = (vencedor == clube) == melhorCaso;
            } else if (empatado[vencedor] && empatado[perdedor]) {
                goleia = (modelo & 4) != 0;
            } else {
                goleia = melhorCaso ? empatado[perdedor] : empatado[vencedor];
            }
            int doVencedor = base + (goleia ? GOLEADA : 1);
            return resultado[g] == MANDANTE
                    ? new Jogo(
                            j.partidaId(), j.rodada(), j.dataHora(), j.mandanteId(), j.visitanteId(), doVencedor, base)
                    : new Jogo(
                            j.partidaId(), j.rodada(), j.dataHora(), j.mandanteId(), j.visitanteId(), base, doVencedor);
        }
    }
}
