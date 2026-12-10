package br.com.gestaofutebol.elenco.dominio;

import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Atleta do elenco de um clube. O status não fica aqui: é derivado pela {@link CalculadoraDeStatus}. */
public record Atleta(UUID id, UUID clubeId, String nome, Posicao posicao, LocalDate dataNascimento, boolean ativo) {

    public static final int TAMANHO_MAXIMO_NOME = 120;

    public Atleta {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(posicao, "posicao");
        Objects.requireNonNull(dataNascimento, "dataNascimento");
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("nome é obrigatório");
        }
        nome = nome.strip().replaceAll("\\s+", " ");
        if (nome.length() > TAMANHO_MAXIMO_NOME) {
            throw new IllegalArgumentException("nome deve ter no máximo " + TAMANHO_MAXIMO_NOME + " caracteres");
        }
    }

    public static Atleta novo(UUID clubeId, String nome, Posicao posicao, LocalDate dataNascimento, LocalDate hoje) {
        validarNascimento(dataNascimento, hoje);
        return new Atleta(UUID.randomUUID(), clubeId, nome, posicao, dataNascimento, true);
    }

    public Atleta comDados(String novoNome, Posicao novaPosicao, LocalDate novoNascimento, LocalDate hoje) {
        validarNascimento(novoNascimento, hoje);
        return new Atleta(id, clubeId, novoNome, novaPosicao, novoNascimento, ativo);
    }

    public Atleta inativado() {
        return new Atleta(id, clubeId, nome, posicao, dataNascimento, false);
    }

    public Atleta reativado() {
        return new Atleta(id, clubeId, nome, posicao, dataNascimento, true);
    }

    public String nomeParaBusca() {
        return normalizarParaBusca(nome);
    }

    /** Minúsculas, sem acentos e com espaços simples: "João  Pedro" e "joao pedro" se encontram. */
    public static String normalizarParaBusca(String texto) {
        return TextoDeBusca.normalizar(texto);
    }

    private static void validarNascimento(LocalDate nascimento, LocalDate hoje) {
        Objects.requireNonNull(nascimento, "dataNascimento");
        if (!nascimento.isBefore(hoje)) {
            throw new IllegalArgumentException("data de nascimento deve ser anterior a hoje");
        }
    }
}
