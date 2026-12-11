package br.com.gestaofutebol.privacidade.adaptadores;

import br.com.gestaofutebol.privacidade.aplicacao.PropriedadesDaPrivacidade;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropriedadesDaPrivacidade.class)
class ConfiguracaoDaPrivacidade {}
