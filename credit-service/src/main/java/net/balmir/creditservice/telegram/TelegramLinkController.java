package net.balmir.creditservice.telegram;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Liaison du compte Telegram depuis la session authentifiee Angular (role CLIENT). */
@RestController
@RequestMapping("/telegram")
@RequiredArgsConstructor
public class TelegramLinkController {

    private final TelegramService telegram;

    @PostMapping("/link-code")
    public TelegramService.LinkCode linkCode(@AuthenticationPrincipal Jwt jwt) {
        return telegram.createLinkCode(jwt.getSubject());
    }

    @GetMapping("/status")
    public Map<String, Boolean> status(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("linked", telegram.isLinked(jwt.getSubject()));
    }

    @DeleteMapping("/link")
    public ResponseEntity<Void> unlink(@AuthenticationPrincipal Jwt jwt) {
        telegram.unlink(jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
