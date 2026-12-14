package com.ledgerflow.subscription;

import com.ledgerflow.common.web.ApiResponse;
import com.ledgerflow.subscription.dto.CreatePlanRequest;
import com.ledgerflow.subscription.dto.CreateSubscriptionRequest;
import com.ledgerflow.subscription.dto.PlanResponse;
import com.ledgerflow.subscription.dto.SubscriptionResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping("/plans")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<PlanResponse>> createPlan(
            @Valid @RequestBody CreatePlanRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(subscriptionService.createPlan(request)));
    }

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<PlanResponse>>> listPlans() {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.listPlans()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> createSubscription(
            @Valid @RequestBody CreateSubscriptionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(subscriptionService.createSubscription(request)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SubscriptionResponse>>> listSubscriptions() {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.listSubscriptions()));
    }

    @PostMapping("/{subscriptionId}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> cancelSubscription(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.cancelSubscription(subscriptionId)));
    }
}
