package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.RegulamentoDisciplinar;
import br.com.gestaofutebol.calendario.dominio.TipoCompeticao;
import br.com.gestaofutebol.clube.dominio.Serie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "competicao")
class CompeticaoEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(name = "nome_busca", nullable = false, length = 120)
    private String nomeBusca;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 1)
    private Serie serie;

    @Column(nullable = false)
    private int temporada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoCompeticao tipo;

    @Column(name = "amarelos_para_suspensao", nullable = false)
    private int amarelosParaSuspensao;

    @Column(name = "jogos_por_vermelho", nullable = false)
    private int jogosPorVermelho;

    @Column(name = "zerar_amarelos_na_rodada")
    private Integer zerarAmarelosNaRodada;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected CompeticaoEntidade() {}

    static CompeticaoEntidade de(Competicao c) {
        CompeticaoEntidade e = new CompeticaoEntidade();
        e.id = c.id();
        e.clubeId = c.clubeId();
        e.copiar(c);
        return e;
    }

    void copiar(Competicao c) {
        nome = c.nome();
        nomeBusca = c.nomeBusca();
        serie = c.serie();
        temporada = c.temporada();
        tipo = c.tipo();
        amarelosParaSuspensao = c.regulamento().amarelosParaSuspensao();
        jogosPorVermelho = c.regulamento().jogosPorVermelho();
        zerarAmarelosNaRodada = c.regulamento().zerarAmarelosNaRodada();
    }

    Competicao paraDominio() {
        return new Competicao(
                id,
                clubeId,
                nome,
                serie,
                temporada,
                tipo,
                new RegulamentoDisciplinar(amarelosParaSuspensao, jogosPorVermelho, zerarAmarelosNaRodada));
    }
}
