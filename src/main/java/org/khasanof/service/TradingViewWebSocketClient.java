package org.khasanof.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.khasanof.enums.TradingSymbol;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class TradingViewWebSocketClient implements WebSocketHandler {

    private static final String URL = "wss://data.tradingview.com/socket.io/websocket";
    private static final String USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private final ObjectMapper objectMapper;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();

    private WebSocketSession webSocketSession;
    private String quoteSession;
    private String chartSession;
    private TradingSymbol selectedSymbol;

    // -------------------------------------------------------------------------
    // Connection
    // -------------------------------------------------------------------------

    public void connect(TradingSymbol symbol) {
        this.selectedSymbol = symbol;
        log.info("Selected symbol: {} ({})", symbol.getDisplayName(), symbol.getSymbol());
        connect();
    }

    public void connect() {
        if (selectedSymbol == null) {
            throw new IllegalStateException("Symbol is not selected. Call connect(TradingSymbol) first.");
        }

        try {
            WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
            headers.add(HttpHeaders.ORIGIN, "https://data.tradingview.com");
            headers.add(HttpHeaders.USER_AGENT, USER_AGENT);

            new StandardWebSocketClient()
                    .execute(this, headers, URI.create(URL))
                    .whenComplete((session, error) -> {
                        if (error != null) {
                            log.error("TradingView WebSocket connection failed", error);
                            reconnect();
                            return;
                        }
                        log.info("Connected to TradingView: {}", session.getId());
                    });
        } catch (Exception e) {
            log.error("Unable to connect TradingView", e);
            reconnect();
        }
    }

    public void subscribe(String symbol) {
        send("quote_add_symbols", quoteSession, symbol);
        log.info("Subscribed to TradingView symbol: {}", symbol);
    }

    private void reconnect() {
        scheduler.schedule(() -> connect(), 5, TimeUnit.SECONDS);
    }

    // -------------------------------------------------------------------------
    // WebSocketHandler
    // -------------------------------------------------------------------------

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        this.webSocketSession = session;
        this.quoteSession = generateSession("qs_");
        this.chartSession = generateSession("cs_");

        log.info("TradingView connected. quoteSession={}, chartSession={}", quoteSession, chartSession);

        send("set_auth_token", "unauthorized_user_token");
        send("quote_create_session", quoteSession);
        send("quote_set_fields", quoteSession, "lp", "volume", "ch", "chp", "lp_time", "currency_code", "exchange", "description");
        send("chart_create_session", chartSession, "");
        subscribe(selectedSymbol.getSymbol());
    }

    @Override
    public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) {
        String payload = message.getPayload().toString();
        messages.add(payload);
        processPayload(payload);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("TradingView WebSocket transport error", exception);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) {
        log.warn("TradingView connection closed: {}", closeStatus);
        reconnect();
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

    // -------------------------------------------------------------------------
    // Incoming messages
    // -------------------------------------------------------------------------

    private void processPayload(String payload) {
        if (payload.startsWith("~m~")) {
            processFrames(payload);
            return;
        }

        if (payload.startsWith("~h~")) {
            sendDirect(payload);
            return;
        }

        log.debug("TradingView message: {}", payload);
    }

    private void processFrames(String payload) {
        int index = 0;

        while (index < payload.length()) {
            if (!payload.startsWith("~m~", index)) {
                break;
            }

            int lengthStart = index + 3;
            int lengthEnd = payload.indexOf("~m~", lengthStart);

            if (lengthEnd == -1) {
                break;
            }

            int length = Integer.parseInt(payload.substring(lengthStart, lengthEnd));
            int dataStart = lengthEnd + 3;
            int dataEnd = dataStart + length;

            if (dataEnd > payload.length()) {
                break;
            }

            String data = payload.substring(dataStart, dataEnd);

            if (data.startsWith("~h~")) {
                sendDirect("~m~" + length + "~m~" + data);
            } else {
                handleJson(data);
            }

            index = dataEnd;
        }
    }

    private void handleJson(String data) {
        try {
            JsonNode root = objectMapper.readTree(data);
            String method = root.path("m").asText();
            JsonNode params = root.path("p");

            switch (method) {
                case "qsd" -> handleQuote(params);
                case "protocol_error" -> log.error("TradingView protocol error: {}", data);
                case "critical_error" -> log.error("TradingView critical error: {}", data);
                default -> log.debug("TradingView event: {}", method);
            }
        } catch (Exception e) {
            log.warn("Cannot parse TradingView message: {}", data, e);
        }
    }

    private void handleQuote(JsonNode params) {
        if (params.size() < 2) {
            return;
        }

        String symbol = params.get(1).path("n").asText();
        JsonNode values = params.get(1).path("v");

        Double price = getDouble(values, "lp");
        Double volume = getDouble(values, "volume");
        Double change = getDouble(values, "ch");
        Double changePercent = getDouble(values, "chp");

        log.info("""
                TradingView quote:
                  symbol={}
                  price={}
                  volume={}
                  change={}
                  changePercent={}
                """, symbol, price, volume, change, changePercent);
    }

    private Double getDouble(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asDouble();
    }

    // -------------------------------------------------------------------------
    // Outgoing messages
    // -------------------------------------------------------------------------

    private void send(String method, Object... params) {
        try {
            String json = objectMapper.writeValueAsString(new Message(method, params));
            sendRaw(json);
        } catch (Exception e) {
            log.error("Cannot send TradingView message", e);
        }
    }

    private void sendRaw(String payload) {
        if (webSocketSession == null || !webSocketSession.isOpen()) {
            return;
        }

        String message = "~m~" + payload.length() + "~m~" + payload;

        try {
            webSocketSession.sendMessage(new TextMessage(message));
        } catch (Exception e) {
            log.error("Cannot send TradingView message", e);
        }
    }

    private void sendDirect(String message) {
        if (webSocketSession == null || !webSocketSession.isOpen()) {
            return;
        }

        try {
            webSocketSession.sendMessage(new TextMessage(message));
        } catch (Exception e) {
            log.error("Cannot send TradingView message", e);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String generateSession(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private record Message(String m, Object[] p) {
    }
}
