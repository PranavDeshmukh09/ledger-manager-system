package com.ledgerflow.event;

import com.ledgerflow.common.web.ApiResponse;
import com.ledgerflow.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Page<AuditLogResponse>>> listAuditLogs(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        UUID tenantId = TenantContext.requireTenantId();
        Page<AuditLogResponse> page = auditLogRepository
                .findAllByTenantIdOrderByCreatedAtDesc(tenantId, pageable)
                .map(AuditLogResponse::from);
        return ResponseEntity.ok(ApiResponse.ok(page));
    }
}
