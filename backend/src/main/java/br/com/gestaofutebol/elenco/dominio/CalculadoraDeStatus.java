package br.com.gestaofutebol.elenco.dominio;

import java.util.Objects;

/**
 * Ponto único de cálculo do status do atleta. Regra pura, sem framework.
 *
 * <p>Precedência (o status mostra o impedimento mais forte; ver ADR 0006):
 *
 * <ol>
 *   <li>LESIONADO: lesão ativa, fora de treino e jogo;
 *   <li>SUSPENSO: não pode jogar a próxima partida da competição;
 *   <li>EM_RETORNO: em transição médica, ainda sem alta;
 *   <li>PENDURADO: só alerta, o atleta continua apto;
 *   <li>APTO.
 * </ol>
 */
public final class CalculadoraDeStatus {

    public StatusAtleta calcular(SituacaoDoAtleta situacao) {
        Objects.requireNonNull(situacao, "situacao");
        if (situacao.medica() == CondicaoMedica.LESIONADO) {
            return StatusAtleta.LESIONADO;
        }
        if (situacao.disciplina() == CondicaoDisciplinar.SUSPENSO) {
            return StatusAtleta.SUSPENSO;
        }
        if (situacao.medica() == CondicaoMedica.EM_RETORNO) {
            return StatusAtleta.EM_RETORNO;
        }
        if (situacao.disciplina() == CondicaoDisciplinar.PENDURADO) {
            return StatusAtleta.PENDURADO;
        }
        return StatusAtleta.APTO;
    }
}
