package com.schoolar.lynx.controller;

import com.schoolar.lynx.domain.dto.LearningProfileDTO;
import com.schoolar.lynx.service.LearningProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/learning-profile")
@RequiredArgsConstructor
public class LearningProfileController {

    private final LearningProfileService service;

    @GetMapping("/me")
    public ResponseEntity<LearningProfileDTO> findMine() {
        return ResponseEntity.ok(service.findMine());
    }

    @PutMapping("/me")
    public ResponseEntity<LearningProfileDTO> updateMine(@Valid @RequestBody LearningProfileDTO dto) {
        return ResponseEntity.ok(service.updateMine(dto));
    }
}
