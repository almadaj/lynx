package com.schoolar.lynx.controller;

import com.schoolar.lynx.domain.dto.AccessCodeResponseDTO;
import com.schoolar.lynx.domain.dto.CreateCodeDTO;
import com.schoolar.lynx.service.AccessCodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/access")
@RequiredArgsConstructor
public class AccessCodeController {

    @Autowired
    private final AccessCodeService accessService;

    @PostMapping
    public ResponseEntity<AccessCodeResponseDTO> create(@RequestBody CreateCodeDTO dto){
        return ResponseEntity.ok(accessService.create(dto));
    }

    @GetMapping
    public ResponseEntity<List<AccessCodeResponseDTO>> listAll(){
        return ResponseEntity.ok(accessService.listAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccessCodeResponseDTO> getById(@PathVariable UUID id){
        return ResponseEntity.ok(accessService.findById(id));
    }

    @PostMapping("/{id}")
    public ResponseEntity<AccessCodeResponseDTO> revokeCode(@PathVariable UUID id){
        return ResponseEntity.ok(accessService.revoke(id));
    }
}
