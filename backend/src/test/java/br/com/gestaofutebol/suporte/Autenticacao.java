package br.com.gestaofutebol.suporte;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.identidade.dominio.Usuario;
import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Utilitários de login para os testes de integração. */
public final class Autenticacao {

    private Autenticacao() {}

    public static MvcResult login(MockMvc mvc, String email, String senha) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha)))
                .andReturn();
    }

    public static String tokenDe(MockMvc mvc, Usuario usuario) throws Exception {
        MvcResult resultado = login(mvc, usuario.email(), Cenario.SENHA_PADRAO);
        status().isOk().match(resultado);
        return JsonPath.read(resultado.getResponse().getContentAsString(), "$.tokenAcesso");
    }

    public static String bearer(MockMvc mvc, Usuario usuario) throws Exception {
        return "Bearer " + tokenDe(mvc, usuario);
    }

    /** Extrai o valor do cookie de renovação do cabeçalho Set-Cookie. */
    public static String cookieRenovacao(MvcResult resultado) {
        String cabecalho = resultado.getResponse().getHeader("Set-Cookie");
        if (cabecalho == null) {
            return null;
        }
        String valor = cabecalho.substring(cabecalho.indexOf('=') + 1);
        return valor.substring(0, valor.indexOf(';'));
    }
}
