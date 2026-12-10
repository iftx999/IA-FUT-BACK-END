package br.com.gestaofutebol.tatica.adaptadores.persistencia;

import br.com.gestaofutebol.tatica.dominio.Desenho;
import br.com.gestaofutebol.tatica.dominio.Escalacao;
import br.com.gestaofutebol.tatica.dominio.Versao;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

@Entity
@Table(name = "escalacao")
class EscalacaoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(name = "partida_id", nullable = false, updatable = false)
    private UUID partidaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private Versao versao;

    @Column(nullable = false)
    private boolean principal;

    @Column(nullable = false, length = 20)
    private String formacao;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "escalacao_atleta", joinColumns = @JoinColumn(name = "escalacao_id"))
    private List<EscaladoEmbutido> atletas = new ArrayList<>();

    /** Consulta própria: duas listas no mesmo join multiplicariam as linhas. */
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @CollectionTable(name = "escalacao_seta", joinColumns = @JoinColumn(name = "escalacao_id"))
    private List<SetaEmbutida> setas = new ArrayList<>();

    protected EscalacaoEntidade() {}

    /** Copia o domínio para a entidade, trocando as listas inteiras de atletas e setas. */
    void copiar(Escalacao e) {
        id = e.id();
        clubeId = e.clubeId();
        partidaId = e.partidaId();
        versao = e.versao();
        principal = e.principal();
        formacao = e.formacao();
        atualizadaEm = e.atualizadaEm();
        atletas.clear();
        for (int i = 0; i < e.titulares().size(); i++) {
            atletas.add(new EscaladoEmbutido(
                    clubeId,
                    e.titulares().get(i),
                    true,
                    i,
                    e.desenho().posicoes().get(i)));
        }
        for (int i = 0; i < e.reservas().size(); i++) {
            atletas.add(new EscaladoEmbutido(clubeId, e.reservas().get(i), false, i, null));
        }
        setas.clear();
        for (int i = 0; i < e.desenho().setas().size(); i++) {
            setas.add(new SetaEmbutida(clubeId, i, e.desenho().setas().get(i)));
        }
    }

    static EscalacaoEntidade nova(Escalacao e) {
        EscalacaoEntidade entidade = new EscalacaoEntidade();
        entidade.copiar(e);
        return entidade;
    }

    Escalacao paraDominio() {
        List<EscaladoEmbutido> ordenados = atletas.stream()
                .sorted(Comparator.comparingInt(EscaladoEmbutido::ordem))
                .toList();
        return new Escalacao(
                id,
                clubeId,
                partidaId,
                versao,
                principal,
                formacao,
                ordenados.stream()
                        .filter(EscaladoEmbutido::titular)
                        .map(EscaladoEmbutido::atletaId)
                        .toList(),
                ordenados.stream()
                        .filter(a -> !a.titular())
                        .map(EscaladoEmbutido::atletaId)
                        .toList(),
                new Desenho(
                        ordenados.stream()
                                .filter(a -> a.livre() != null)
                                .collect(Collectors.toMap(EscaladoEmbutido::ordem, EscaladoEmbutido::livre)),
                        setas.stream()
                                .sorted(Comparator.comparingInt(SetaEmbutida::ordem))
                                .map(SetaEmbutida::paraDominio)
                                .toList()),
                atualizadaEm);
    }
}
