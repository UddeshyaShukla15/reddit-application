package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.*;
import com.mountblue.redditclone.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class ChatController {

    @Autowired private SimpMessagingTemplate messagingTemplate;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private ChatRoomMemberRepository chatRoomMemberRepository;
    @Autowired private UserRepository userRepository;

    // ── INBOX ──────────────────────────────────────────────
    @GetMapping("/chat")
    public String chatInbox(HttpSession session, Model model) {
        String username = (String) session.getAttribute("username");
        if (username == null) return "redirect:/login";

        Long userId = (Long) session.getAttribute("userId");
        List<ChatRoom> rooms = chatRoomRepository.findRoomsByUserId(userId);
        Map<Long, String> roomNames = buildRoomDisplayNames(rooms, username);

        model.addAttribute("currentUser", username);
        model.addAttribute("currentUserId", userId);
        model.addAttribute("rooms", rooms);
        model.addAttribute("roomNames", roomNames);
        return "chat-inbox";
    }

    // ── OPEN A ROOM ────────────────────────────────────────
    @GetMapping("/chat/room/{roomId}")
    public String chatRoom(@PathVariable Long roomId,
                           HttpSession session, Model model) {
        String username = (String) session.getAttribute("username");
        Long userId = (Long) session.getAttribute("userId");
        if (username == null) return "redirect:/login";

        ChatRoom room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found"));

        // Security: must be a member
        List<Long> memberIds = chatRoomMemberRepository.findUserIdsByRoomId(roomId);
        if (!memberIds.contains(userId)) return "redirect:/chat";

        List<ChatMessage> messages = chatMessageRepository.findByRoomId(roomId);

        // Build member usernames for display
        List<String> memberNames = new ArrayList<>();
        for (Long mid : memberIds) {
            userRepository.findById(mid).ifPresent(u -> memberNames.add(u.getUsername()));
        }

        // For DIRECT rooms, show the other person's name as title
        String roomTitle = room.getGroupName();
        if ("DIRECT".equals(room.getRoomType())) {
            if (room.getGroupName() != null && room.getGroupName().contains("||")) {
                String[] parts = room.getGroupName().split("\\|\\|");
                roomTitle = parts[0].equals(username) ? parts[1] : parts[0];
            } else {
                roomTitle = memberNames.stream()
                        .filter(n -> !n.equals(username))
                        .findFirst().orElse("Chat");
            }
        }



        Long inboxUserId = userId;
        List<ChatRoom> rooms = chatRoomRepository.findRoomsByUserId(inboxUserId);

        model.addAttribute("currentUser", username);
        model.addAttribute("currentUserId", userId);
        model.addAttribute("room", room);
        model.addAttribute("roomTitle", roomTitle);
        model.addAttribute("messages", messages);
        model.addAttribute("memberNames", memberNames);
        model.addAttribute("rooms", rooms);

        Map<Long, String> roomNames = buildRoomDisplayNames(rooms, username);
        model.addAttribute("roomNames", roomNames);

        return "chat-room";
    }

    // ── INCREMENTAL MESSAGES API (fallback/live sync) ──────
    @GetMapping("/chat/room/{roomId}/messages")
    @ResponseBody
    public List<Map<String, Object>> getRoomMessages(@PathVariable Long roomId,
                                                     @RequestParam(required = false, defaultValue = "0") Long afterId,
                                                     HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) return List.of();

        // Security: requester must be a member of the room
        List<Long> memberIds = chatRoomMemberRepository.findUserIdsByRoomId(roomId);
        if (!memberIds.contains(userId)) return List.of();

        return chatMessageRepository.findByRoomId(roomId).stream()
                .filter(m -> m.getId() != null && m.getId() > afterId)
                .map(m -> {
                    Map<String, Object> data = new HashMap<>();
                    data.put("id", m.getId());
                    data.put("senderUsername", m.getSenderUsername());
                    data.put("content", m.getContent());
                    data.put("chatRoomId", m.getChatRoomId());
                    data.put("sentAt", m.getSentAt() != null ? m.getSentAt().toString() : null);
                    return data;
                })
                .collect(Collectors.toList());
    }

    // ── CREATE DIRECT CHAT ─────────────────────────────────
    @PostMapping("/chat/direct")
    public String startDirect(@RequestParam String username,
                              HttpSession session) {
        String currentUsername = (String) session.getAttribute("username");
        Long currentUserId = (Long) session.getAttribute("userId");
        if (currentUsername == null) return "redirect:/login";

        Optional<User> targetOpt = userRepository.findByUsername(username);
        if (targetOpt.isEmpty()) return "redirect:/chat?error=User+not+found";
        if (username.equals(currentUsername)) return "redirect:/chat?error=Cannot+chat+with+yourself";

        Long targetId = targetOpt.get().getId();

        // Check if direct room already exists
        Optional<ChatRoom> existing = chatRoomRepository.findDirectRoom(currentUserId, targetId);
        if (existing.isPresent()) {
            return "redirect:/chat/room/" + existing.get().getId();
        }

        // Create new direct room
        ChatRoom room = new ChatRoom();
        room.setRoomType("DIRECT");
        room.setCreatedById(currentUserId);
        // Store both usernames so each side can show the other person's name
        room.setGroupName(currentUsername + "||" + username);
        chatRoomRepository.save(room);

        ChatRoomMember m1 = new ChatRoomMember();
        m1.setChatRoomId(room.getId());
        m1.setUserId(currentUserId);
        chatRoomMemberRepository.save(m1);

        ChatRoomMember m2 = new ChatRoomMember();
        m2.setChatRoomId(room.getId());
        m2.setUserId(targetId);
        chatRoomMemberRepository.save(m2);

        return "redirect:/chat/room/" + room.getId();
    }

    // ── CREATE GROUP CHAT ──────────────────────────────────
    @PostMapping("/chat/group")
    public String createGroup(@RequestParam String groupName,
                              @RequestParam List<String> usernames,
                              HttpSession session) {
        String currentUsername = (String) session.getAttribute("username");
        Long currentUserId = (Long) session.getAttribute("userId");
        if (currentUsername == null) return "redirect:/login";

        ChatRoom room = new ChatRoom();
        room.setRoomType("GROUP");
        room.setGroupName(groupName);
        room.setCreatedById(currentUserId);
        chatRoomRepository.save(room);

        // Add creator
        ChatRoomMember creator = new ChatRoomMember();
        creator.setChatRoomId(room.getId());
        creator.setUserId(currentUserId);
        chatRoomMemberRepository.save(creator);

        // Add selected members
        for (String uname : usernames) {
            userRepository.findByUsername(uname).ifPresent(u -> {
                ChatRoomMember m = new ChatRoomMember();
                m.setChatRoomId(room.getId());
                m.setUserId(u.getId());
                chatRoomMemberRepository.save(m);
            });
        }

        return "redirect:/chat/room/" + room.getId();
    }

    // ── SEND MESSAGE (WebSocket) ───────────────────────────
    @MessageMapping("/chat.send")
    public void sendMessage(@Payload ChatMessage message) {
        message.setSentAt(java.time.LocalDateTime.now());
        chatMessageRepository.save(message);
        messagingTemplate.convertAndSend("/topic/room/" + message.getChatRoomId(), message);
    }

    // ── VALIDATE USER API ──────────────────────────────────
    @GetMapping("/chat/validate-user")
    @ResponseBody
    public Map<String, Object> validateUser(@RequestParam String username,
                                            HttpSession session) {
        String currentUser = (String) session.getAttribute("username");
        if (currentUser == null) return Map.of("valid", false, "error", "Not logged in");
        if (username.equals(currentUser)) return Map.of("valid", false, "error", "You cannot chat with yourself");
        boolean exists = userRepository.findByUsername(username).isPresent();
        if (!exists) return Map.of("valid", false, "error", "User \"" + username + "\" not found");
        return Map.of("valid", true);
    }

    // ── SEARCH USERS API (for group member picker) ─────────
    @GetMapping("/chat/search-users")
    @ResponseBody
    public List<Map<String, String>> searchUsers(@RequestParam String q,
                                                 HttpSession session) {
        Long currentUserId = (Long) session.getAttribute("userId");
        if (currentUserId == null) return List.of();

        return userRepository.searchByUsernameExcluding(currentUserId, q,
                        org.springframework.data.domain.PageRequest.of(0, 8))
                .stream()
                .map(u -> Map.of("username", u.getUsername()))
                .toList();
    }

    private Map<Long, String> buildRoomDisplayNames(List<ChatRoom> rooms, String currentUsername) {
        Map<Long, String> names = new HashMap<>();
        for (ChatRoom room : rooms) {
            if ("GROUP".equals(room.getRoomType())) {
                names.put(room.getId(), room.getGroupName() != null ? room.getGroupName() : "Group");
            } else {
                // Try to get name from stored groupName field first
                if (room.getGroupName() != null && room.getGroupName().contains("||")) {
                    String[] parts = room.getGroupName().split("\\|\\|");
                    String displayName = parts[0].equals(currentUsername) ? parts[1] : parts[0];
                    names.put(room.getId(), displayName);
                } else {
                    // Fallback: look up members from DB and find the other person
                    List<Long> memberIds = chatRoomMemberRepository.findUserIdsByRoomId(room.getId());
                    String otherName = memberIds.stream()
                            .filter(id -> {
                                Optional<User> u = userRepository.findById(id);
                                return u.isPresent() && !u.get().getUsername().equals(currentUsername);
                            })
                            .map(id -> userRepository.findById(id)
                                    .map(User::getUsername)
                                    .orElse("Unknown"))
                            .findFirst()
                            .orElse("Direct Message");
                    names.put(room.getId(), otherName);

                    // Also fix the room in DB so next time it uses the fast path
                    if (!otherName.equals("Direct Message")) {
                        room.setGroupName(currentUsername + "||" + otherName);
                        chatRoomRepository.save(room);
                    }
                }
            }
        }
        return names;
    }
}