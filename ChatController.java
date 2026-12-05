package com.chat.webchat;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Controller
public class ChatController {

    private final SimpMessagingTemplate messagingTemplate;
    private final Map<String, Map<String, String>> roomUsers = new ConcurrentHashMap<>();

    public ChatController(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.addUser")
    public void addUser(@Payload ChatMessage chatMessage, SimpMessageHeaderAccessor headerAccessor) {
        String sessionId = headerAccessor.getSessionId();
        String roomId = chatMessage.getRoomId();
        String username = chatMessage.getSender();

        headerAccessor.getSessionAttributes().put("username", username);
        headerAccessor.getSessionAttributes().put("roomId", roomId);

        roomUsers.computeIfAbsent(roomId, k -> new ConcurrentHashMap<>()).put(sessionId, username);
        broadcastRoomUsers(roomId);
    }

    @MessageMapping("/chat.privateMessage")
    public void sendPrivateMessage(@Payload ChatMessage chatMessage) {
        String destination = "/queue/messages-" + chatMessage.getRoomId() + "-" + chatMessage.getRecipient();
        messagingTemplate.convertAndSend(destination, chatMessage);
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.wrap(event.getMessage());
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs == null) {
            return;
        }

        String roomId = (String) attrs.get("roomId");
        String sessionId = event.getSessionId();

        if (roomId != null && roomUsers.containsKey(roomId)) {
            Map<String, String> usersInRoom = roomUsers.get(roomId);
            if (usersInRoom.remove(sessionId) != null) {
                if (usersInRoom.isEmpty()) {
                    roomUsers.remove(roomId);
                } else {
                    broadcastRoomUsers(roomId);
                }
            }
        }
    }

    private void broadcastRoomUsers(String roomId) {
        Map<String, String> usersInRoom = roomUsers.getOrDefault(roomId, Collections.emptyMap());
        ChatMessage userListMsg = new ChatMessage();
        userListMsg.setType(ChatMessage.MessageType.USERS);
        userListMsg.setOnlineUsers(new HashSet<>(usersInRoom.values()));
        messagingTemplate.convertAndSend("/topic/users-" + roomId, userListMsg);
    }
}
