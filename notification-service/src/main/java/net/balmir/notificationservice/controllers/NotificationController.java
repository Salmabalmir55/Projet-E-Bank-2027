package net.balmir.notificationservice.controllers;

import lombok.RequiredArgsConstructor;
import net.balmir.notificationservice.dto.NotificationView;
import net.balmir.notificationservice.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Notifications du client connecte (identifie par le sujet du jeton Keycloak). */
@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @GetMapping("/mine")
    public List<NotificationView> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.forCustomer(jwt.getSubject()).stream().map(NotificationView::from).toList();
    }

    @GetMapping("/mine/unread-count")
    public Map<String, Long> unread(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("count", service.unreadCount(jwt.getSubject()));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<NotificationView> markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.markRead(id, jwt.getSubject())
                .map(n -> ResponseEntity.ok(NotificationView.from(n)))
                .orElse(ResponseEntity.notFound().build());
    }
}
