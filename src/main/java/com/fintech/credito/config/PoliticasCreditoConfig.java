package com.fintech.credito.config;

import com.fintech.credito.domain.PoliticaConsignadoClt;
import com.fintech.credito.domain.PoliticaConsignadoServidorFederal;
import com.fintech.credito.domain.PoliticaConservadora;
import com.fintech.credito.domain.PoliticaCredito;
import com.fintech.credito.domain.PoliticaFlexivel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PoliticasCreditoConfig {

    @Bean
    public PoliticaCredito politicaConservadora() {
        return new PoliticaConservadora();
    }

    @Bean
    public PoliticaCredito politicaFlexivel() {
        return new PoliticaFlexivel();
    }

    @Bean
    public PoliticaCredito politicaConsignadoClt() {
        return new PoliticaConsignadoClt();
    }

    @Bean
    public PoliticaCredito politicaConsignadoServidorFederal() {
        return new PoliticaConsignadoServidorFederal();
    }
}
