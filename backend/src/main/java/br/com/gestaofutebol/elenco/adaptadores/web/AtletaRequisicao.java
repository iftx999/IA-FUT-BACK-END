package br.com.gestaofutebol.elenco.adaptadores.web;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Dados editáveis do atleta. O status não entra: é sempre derivado. */
public record AtletaRequisicao(
        @NotBlank @Size(max = Atleta.TAMANHO_MAXIMO_NOME) String nome,
        @NotNull Posicao posicao,
        @NotNull @Past LocalDate dataNascimento) {}
