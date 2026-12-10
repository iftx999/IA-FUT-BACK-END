package br.com.gestaofutebol.importacao.adaptadores;

import br.com.gestaofutebol.importacao.aplicacao.PropriedadesDaImportacao;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropriedadesDaImportacao.class)
class ConfiguracaoDaImportacao {}
