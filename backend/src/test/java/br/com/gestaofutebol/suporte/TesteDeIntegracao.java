package br.com.gestaofutebol.suporte;

import br.com.gestaofutebol.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Contexto completo com PostgreSQL real (Testcontainers). O contexto é reaproveitado entre classes. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({
    TestcontainersConfiguration.class,
    Cenario.class,
    ConectorProgramavel.class,
    ProcessadorDeTeste.class,
    EncerramentosDePartida.class,
    FilaDeEventos.class,
    IaProgramavel.class,
    WhatsappProgramavel.class
})
public @interface TesteDeIntegracao {}
