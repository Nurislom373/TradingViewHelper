package org.khasanof.config;

import lombok.Data;
import org.khasanof.enums.TradingSymbol;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "tradingview")
public class TradingViewProperties {

    private TradingSymbol symbol;
}
