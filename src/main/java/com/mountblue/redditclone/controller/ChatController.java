package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.ChatMessage;
import com.mountblue.redditclone.repository.ChatMessageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import jakarta.servlet.http.HttpSession;
import java.util.List;

@Controller
public class ChatController {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    // Page to open a DM conversation with another user
    @GetMapping("/chat/{username}")
    public String chatPage(@PathVariable String username,
                           HttpSession session, Model model) {
        String currentUser = (String) session.getAttribute("username");
        if (currentUser == null) return "redirect:/login";

        List<ChatMessage> history = chatMessageRepository.findConversation(currentUser, username);
        List<String> conversations = chatMessageRepository.findConversationPartners(currentUser);

        model.addAttribute("otherUser", username);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("messages", history);
        model.addAttribute("conversations", conversations);
        return "chat";
    }

    // Handles incoming WebSocket messages sent to /app/chat.send
    @MessageMapping("/chat.send")
    public void sendMessage(@Payload ChatMessage message) {
        chatMessageRepository.save(message);

        String room = buildRoomKey(message.getSenderUsername(), message.getReceiverUsername());
        messagingTemplate.convertAndSend("/topic/chat/" + room, message);
    }

    @GetMapping("/chat")
    public String chatInbox(HttpSession session, Model model) {
        String currentUser = (String) session.getAttribute("username");
        if (currentUser == null) return "redirect:/login";

        List<String> conversations = chatMessageRepository.findConversationPartners(currentUser);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        return "chat-inbox";
    }

    private String buildRoomKey(String user1, String user2) {
        // Always sort alphabetically so alice+bob and bob+alice get the same key
        if (user1.compareToIgnoreCase(user2) <= 0) {
            return user1 + "_" + user2;
        } else {
            return user2 + "_" + user1;
        }
    }
}