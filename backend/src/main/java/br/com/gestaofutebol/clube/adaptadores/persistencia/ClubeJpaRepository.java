package br.com.gestaofutebol.clube.adaptadores.persistencia;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ClubeJpaRepository extends JpaRepository<ClubeEntidade, UUID> {}
