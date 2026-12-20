package com.schoolar.lynx.controller;

import com.schoolar.lynx.domain.dto.CompanyCurriculumDTO;
import com.schoolar.lynx.service.CompanyCurriculumService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/company")
@RequiredArgsConstructor
public class CompanyCurriculumController {

    private final CompanyCurriculumService service;

    @GetMapping("/{companyId}/curriculum")
    public ResponseEntity<CompanyCurriculumDTO> findByCompany(@PathVariable UUID companyId) {
        return ResponseEntity.ok(service.findByCompany(companyId));
    }

    @PutMapping("/{companyId}/curriculum")
    public ResponseEntity<CompanyCurriculumDTO> update(
            @PathVariable UUID companyId,
            @Valid @RequestBody CompanyCurriculumDTO dto) {
        return ResponseEntity.ok(service.update(companyId, dto));
    }
}
