package net.balmir.creditservice.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.balmir.creditservice.dto.CreditRequestCreate;
import net.balmir.creditservice.dto.CreditRequestView;
import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.service.CreditRequestService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

/**
 * API de depot et de consultation des demandes de credit.
 *
 * NOTE: l'identite du client est lue provisoirement dans l'en-tete X-Customer-Id.
 * Elle sera remplacee par l'identite verifiee du jeton Keycloak lors de la
 * mise en place de la securite.
 */
@RestController
@RequestMapping("/credits")
@RequiredArgsConstructor
public class CreditRequestController {

    static final String CUSTOMER_HEADER = "X-Customer-Id";

    private final CreditRequestService service;

    @PostMapping
    public ResponseEntity<CreditRequestView> submit(
            @RequestHeader(CUSTOMER_HEADER) String customerId,
            @Valid @RequestBody CreditRequestCreate body) {
        CreditRequestView created = CreditRequestView.from(
                service.submit(customerId, body.amount(), body.durationMonths(), Channel.ANGULAR));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{reference}").buildAndExpand(created.reference()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/mine")
    public List<CreditRequestView> mine(@RequestHeader(CUSTOMER_HEADER) String customerId) {
        return service.findByCustomer(customerId).stream().map(CreditRequestView::from).toList();
    }

    @GetMapping("/{reference}")
    public CreditRequestView get(
            @RequestHeader(CUSTOMER_HEADER) String customerId,
            @PathVariable String reference) {
        return CreditRequestView.from(service.getOwned(reference, customerId));
    }
}
