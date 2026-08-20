package org.khasanof.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TradingSymbol {

    BTC("Bitcoin", "BINANCE:BTCUSDT"),
    ETH("Ethereum", "BINANCE:ETHUSDT"),
    XAUUSD("Gold (Tilla)", "FX:XAUUSD"),
    XAGUSD("Silver (Kumush)", "FX:XAGUSD"),
    COPPER("Copper (Mis)", "COMEX:HG1!"),
    EURUSD("EUR/USD", "FX:EURUSD"),
    USDJPY("USD/JPY", "FX:USDJPY"),
    AAPL("Apple", "NASDAQ:AAPL"),
    SPX("S&P 500", "SP:SPX"),
    OIL("Crude Oil", "TVC:USOIL");

    private final String displayName;
    private final String symbol;

    public static TradingSymbol fromInput(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("Symbol is empty");
        }

        String normalized = input.trim().toUpperCase();

        for (TradingSymbol tradingSymbol : values()) {
            if (tradingSymbol.name().equals(normalized)) {
                return tradingSymbol;
            }
        }

        return switch (normalized) {
            case "GOLD" -> XAUUSD;
            case "SILVER" -> XAGUSD;
            default -> throw new IllegalArgumentException("Unknown symbol: " + input);
        };
    }
}
