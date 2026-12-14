package net.balmir.creditservice.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.balmir.creditservice.dto.AdvisorCreditView;
import net.balmir.creditservice.dto.CreditRequestCreate;
import net.balmir.creditservice.dto.CreditRequestView;
import net.balmir.creditservice.dto.DashboardStats;
import net.balmir.creditservice.dto.DecisionRequest;
import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.service.CreditRequestService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.util.List;

/**
 * API de depot, de consultation et de traitement des demandes de credit.
 * L'identite vient du jeton Keycloak verifie: le sujet (sub) du jeton identifie le
 * client, jamais une valeur envoyee par l'appelant. Les roles sont controles dans
 * SecurityConfig.
 */
@RestController
@RequestMapping("/credits")
@RequiredArgsConstructor
public class CreditRequestController {

    private final CreditRequestService service;

    @PostMapping
    public ResponseEntity<CreditRequestView> submit(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreditRequestCreate body) {
        CreditRequestView created = CreditRequestView.from(
                service.submit(jwt.getSubject(), body.amount(), body.durationMonths(), Channel.ANGULAR));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{reference}").buildAndExpand(created.reference()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/mine")
    public List<CreditRequestView> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.findByCustomer(jwt.getSubject()).stream().map(CreditRequestView::from).toList();
    }

    @GetMapping("/{reference}")
    public CreditRequestView get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String reference) {
        return CreditRequestView.from(service.getOwned(reference, jwt.getSubject()));
    }

    // ---- Espace conseiller ----

    @GetMapping
    public List<AdvisorCreditView> all(@RequestParam(required = false) CreditStatus status) {
        return service.findAll(status).stream().map(AdvisorCreditView::from).toList();
    }

    @PostMapping("/{reference}/decision")
    public AdvisorCreditView decide(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String reference,
            @Valid @RequestBody DecisionRequest body) {
        return AdvisorCreditView.from(
                service.decide(reference, body.decision(), body.reason(), jwt.getClaimAsString("preferred_username")));
    }

    /** Tableau de bord: compteurs par statut et delai moyen de decision, sur une periode optionnelle. */
    @GetMapping("/dashboard")
    public DashboardStats dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.dashboard(from, to);
    }
}
