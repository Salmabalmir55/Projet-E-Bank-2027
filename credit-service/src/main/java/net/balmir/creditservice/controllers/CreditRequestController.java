package net.balmir.creditservice.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.balmir.creditservice.dto.AdvisorCreditView;
import net.balmir.creditservice.dto.CreditRequestCreate;
import net.balmir.creditservice.dto.CreditRequestView;
import net.balmir.creditservice.dto.DecisionRequest;
import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.service.CreditRequestService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

/**
 * API de depot et de consultation des demandes de credit.
 *
 * NOTE: l'identite du client (X-Customer-Id) et celle du conseiller (X-Advisor-Id)
 * sont lues provisoirement dans des en-tetes. Elles seront remplacees par
 * l'identite verifiee du jeton Keycloak, et les endpoints du conseiller seront
 * reserves au role conseiller, lors de la mise en place de la securite.
 */
@RestController
@RequestMapping("/credits")
@RequiredArgsConstructor
public class CreditRequestController {

    static final String CUSTOMER_HEADER = "X-Customer-Id";
    static final String ADVISOR_HEADER = "X-Advisor-Id";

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

    // ---- Espace conseiller ----

    @GetMapping
    public List<AdvisorCreditView> all(@RequestParam(required = false) CreditStatus status) {
        return service.findAll(status).stream().map(AdvisorCreditView::from).toList();
    }

    @PostMapping("/{reference}/decision")
    public AdvisorCreditView decide(
            @RequestHeader(ADVISOR_HEADER) String advisorId,
            @PathVariable String reference,
            @Valid @RequestBody DecisionRequest body) {
        return AdvisorCreditView.from(
                service.decide(reference, body.decision(), body.reason(), advisorId));
    }
}
