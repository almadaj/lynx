package com.schoolar.lynx.controller;

import com.schoolar.lynx.domain.dto.DashboardDTO;
import com.schoolar.lynx.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/company")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService service;

    @GetMapping("/{companyId}/dashboard")
    public ResponseEntity<DashboardDTO> findMine(@PathVariable UUID companyId) {
        return ResponseEntity.ok(service.findMine(companyId));
    }
}
