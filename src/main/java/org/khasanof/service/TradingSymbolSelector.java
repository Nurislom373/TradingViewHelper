package org.khasanof.service;

import org.khasanof.config.TradingViewProperties;
import org.khasanof.enums.TradingSymbol;
import org.springframework.stereotype.Component;

import java.util.Scanner;

@Component
public class TradingSymbolSelector {

    private final TradingViewProperties properties;

    public TradingSymbolSelector(TradingViewProperties properties) {
        this.properties = properties;
    }

    public TradingSymbol resolve(String[] args) {
        TradingSymbol fromArgs = resolveFromArgs(args);
        if (fromArgs != null) {
            return fromArgs;
        }

        if (properties.getSymbol() != null) {
            return properties.getSymbol();
        }

        return selectFromConsole();
    }

    private TradingSymbol resolveFromArgs(String[] args) {
        for (String arg : args) {
            if (arg.startsWith("--tradingview.symbol=")) {
                return TradingSymbol.fromInput(arg.substring("--tradingview.symbol=".length()));
            }
            if (arg.startsWith("--symbol=")) {
                return TradingSymbol.fromInput(arg.substring("--symbol=".length()));
            }
        }
        return null;
    }

    private TradingSymbol selectFromConsole() {
        Scanner scanner = new Scanner(System.in);
        TradingSymbol[] symbols = TradingSymbol.values();

        System.out.println();
        System.out.println("=== TradingView — select symbol ===");
        for (int i = 0; i < symbols.length; i++) {
            TradingSymbol symbol = symbols[i];
            System.out.printf(
                    "%2d. %-8s %s (%s)%n",
                    i + 1,
                    symbol.name(),
                    symbol.getDisplayName(),
                    symbol.getSymbol()
            );
        }
        System.out.println();

        while (true) {
            System.out.print("Enter number or code (e.g. 1 or XAUUSD): ");
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            try {
                int index = Integer.parseInt(input);
                if (index >= 1 && index <= symbols.length) {
                    return symbols[index - 1];
                }
                System.out.println("Invalid number. Try again.");
            } catch (NumberFormatException ignored) {
                try {
                    return TradingSymbol.fromInput(input);
                } catch (IllegalArgumentException e) {
                    System.out.println("Unknown symbol. Try again.");
                }
            }
        }
    }
}
