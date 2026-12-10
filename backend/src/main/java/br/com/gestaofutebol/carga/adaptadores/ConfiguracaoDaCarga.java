package br.com.gestaofutebol.carga.adaptadores;

import br.com.gestaofutebol.carga.aplicacao.PropriedadesDaCarga;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropriedadesDaCarga.class)
class ConfiguracaoDaCarga {}
