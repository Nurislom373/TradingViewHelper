package org.khasanof.config;

import lombok.RequiredArgsConstructor;
import org.khasanof.enums.TradingSymbol;
import org.khasanof.service.TradingSymbolSelector;
import org.khasanof.service.TradingViewWebSocketClient;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(TradingViewProperties.class)
public class TradingViewConfig {

    private final TradingViewWebSocketClient client;
    private final TradingSymbolSelector symbolSelector;

    @Bean
    public CommandLineRunner tradingViewConnection() {
        return args -> {
            TradingSymbol symbol = symbolSelector.resolve(args);
            client.connect(symbol);
        };
    }
}
