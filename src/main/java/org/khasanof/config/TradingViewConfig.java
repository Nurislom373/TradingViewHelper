package org.khasanof.config;

import lombok.RequiredArgsConstructor;
import org.khasanof.service.TradingViewWebSocketClient;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class TradingViewConfig {

    private final TradingViewWebSocketClient client;

    @Bean
    public CommandLineRunner tradingViewConnection() {
        return args -> client.connect();
    }
}
