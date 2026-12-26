package tn.esprit.najda.livetrackingservice.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tn.esprit.najda.livetrackingservice.dto.TrackingUpdateMessage;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class LiveTrackingWebSocketHandler extends TextWebSocketHandler {

    public static final String ENTITY_ID_ATTR = "entityId";
    public static final String ALL_CHANNEL = "all";

    private final JsonMapper jsonMapper;
    private final ConcurrentHashMap<String, Set<WebSocketSession>> channels = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String channelKey = (String) session.getAttributes().get(ENTITY_ID_ATTR);
        if (channelKey == null || channelKey.isBlank()) {
            closeQuietly(session, CloseStatus.BAD_DATA);
            return;
        }

        channels.computeIfAbsent(channelKey, k -> ConcurrentHashMap.newKeySet()).add(session);
        log.info("WebSocket connected: sessionId={} channel={}", session.getId(), channelKey);

        TrackingUpdateMessage ack = new TrackingUpdateMessage(
                "CONNECTED", "SYSTEM", channelKey, null, null,
                null, null, null, null, null, null, Instant.now(),
                null, null, null, null
        );
        sendToSession(session, ack);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        if ("PING".equalsIgnoreCase(message.getPayload().trim())) {
            sendRaw(session, "PONG");
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeSession(session);
        log.info("WebSocket disconnected: sessionId={} status={}", session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.warn("WebSocket transport error on sessionId={}: {}", session.getId(), exception.getMessage());
        removeSession(session);
        closeQuietly(session, CloseStatus.SERVER_ERROR);
    }

    public void broadcastUpdate(TrackingUpdateMessage payload) {
        String json = jsonMapper.writeValueAsString(payload);

        if (payload.entityId() != null) {
            broadcastToChannel(payload.entityId(), json);
        }
        if (payload.incidentId() != null && !payload.incidentId().equals(payload.entityId())) {
            broadcastToChannel(payload.incidentId(), json);
        }
        broadcastToChannel(ALL_CHANNEL, json);
    }

    private void broadcastToChannel(String channelKey, String jsonPayload) {
        Set<WebSocketSession> sessions = channels.get(channelKey);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                sessions.remove(session);
                continue;
            }
            sendRaw(session, jsonPayload);
        }
    }

    private void sendToSession(WebSocketSession session, TrackingUpdateMessage message) {
        sendRaw(session, jsonMapper.writeValueAsString(message));
    }

    private void sendRaw(WebSocketSession session, String payload) {
        synchronized (session) {
            if (!session.isOpen()) {
                return;
            }
            try {
                session.sendMessage(new TextMessage(payload));
            } catch (IOException ex) {
                log.warn("Failed sending WebSocket message to sessionId={}: {}", session.getId(), ex.getMessage());
                removeSession(session);
            }
        }
    }

    private void removeSession(WebSocketSession session) {
        Object channelAttr = session.getAttributes().get(ENTITY_ID_ATTR);
        if (channelAttr instanceof String channelKey) {
            Set<WebSocketSession> sessions = channels.get(channelKey);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    channels.remove(channelKey, sessions);
                }
            }
        }
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            if (session.isOpen()) {
                session.close(status);
            }
        } catch (IOException ignored) {
        }
    }
}