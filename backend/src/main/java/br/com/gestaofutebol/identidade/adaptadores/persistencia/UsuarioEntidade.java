package br.com.gestaofutebol.identidade.adaptadores.persistencia;

import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "usuario")
class UsuarioEntidade {

    @Id
    private UUID id;

    @Column(name = "clube_id", nullable = false, updatable = false)
    private UUID clubeId;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Perfil perfil;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "convite_pendente", nullable = false)
    private boolean convitePendente;

    @Column(name = "senha_definida_em")
    private Instant senhaDefinidaEm;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected UsuarioEntidade() {}

    static UsuarioEntidade de(Usuario u) {
        UsuarioEntidade e = new UsuarioEntidade();
        e.id = u.id();
        e.clubeId = u.clubeId();
        e.copiar(u);
        return e;
    }

    void copiar(Usuario u) {
        nome = u.nome();
        email = u.email();
        senhaHash = u.senhaHash();
        perfil = u.perfil();
        ativo = u.ativo();
        convitePendente = u.convitePendente();
        senhaDefinidaEm = u.senhaDefinidaEm();
    }

    Usuario paraDominio() {
        return new Usuario(id, clubeId, nome, email, senhaHash, perfil, ativo, convitePendente, senhaDefinidaEm);
    }
}
