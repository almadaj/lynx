package com.schoolar.lynx.controller;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.service.EssayBaseTextService;
import com.schoolar.lynx.service.EssayCorrectionService;
import com.schoolar.lynx.domain.enums.EssayCategory;
import com.schoolar.lynx.domain.enums.EssayRecommendedLevel;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.QuestionAuthorFilter;
import com.schoolar.lynx.service.EssayQuotaService;
import com.schoolar.lynx.service.EssayReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/essay")
public class EssayController {

    private final EssayBaseTextService baseTextService;
    private final EssayCorrectionService correctionService;
    private final EssayQuotaService quotaService;
    private final EssayReviewService reviewService;

    @GetMapping("/profiles")
    public ResponseEntity<List<CertificationProfileSummaryDTO>> findProfiles() {
        return ResponseEntity.ok(correctionService.findProfiles());
    }

    @GetMapping("/quota")
    public ResponseEntity<EssayQuotaDTO> getQuota() {
        return ResponseEntity.ok(quotaService.getQuota());
    }

    @GetMapping("/base-text")
    public ResponseEntity<List<EssayBaseTextSummaryDTO>> findBaseTexts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer privacy,
            @RequestParam(required = false) EssayCategory category,
            @RequestParam(required = false) Language language,
            @RequestParam(required = false) EssayRecommendedLevel recommendedLevel,
            @RequestParam(required = false) QuestionAuthorFilter author
    ) {
        return ResponseEntity.ok(baseTextService.findAll(search, privacy, category, language, recommendedLevel, author));
    }

    @GetMapping("/base-text/{id}")
    public ResponseEntity<EssayBaseTextResponseDTO> findBaseTextById(@PathVariable UUID id) {
        return ResponseEntity.ok(baseTextService.findById(id));
    }

    @GetMapping("/base-text/{id}/attempts")
    public ResponseEntity<List<EssayCorrectionDetailDTO>> findAttempts(@PathVariable UUID id) {
        return ResponseEntity.ok(correctionService.findAttempts(id));
    }

    @PostMapping("/base-text")
    public ResponseEntity<EssayBaseTextResponseDTO> createBaseText(@Valid @RequestBody EssayBaseTextRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(baseTextService.create(dto));
    }

    @PutMapping("/base-text/{id}")
    public ResponseEntity<EssayBaseTextResponseDTO> updateBaseText(
            @PathVariable UUID id,
            @Valid @RequestBody EssayBaseTextRequestDTO dto
    ) {
        return ResponseEntity.ok(baseTextService.update(id, dto));
    }

    @DeleteMapping("/base-text/{id}")
    public ResponseEntity<Void> deleteBaseText(@PathVariable UUID id) {
        baseTextService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // 202: a tentativa volta com aiStatus PENDING e a IA corrige em segundo plano
    @PostMapping("/correct")
    public ResponseEntity<EssayCorrectionDetailDTO> correct(@Valid @RequestBody EssayCorrectionRequestDTO dto) {
        return ResponseEntity.accepted().body(correctionService.correct(dto));
    }

    // Nova tentativa da IA para uma correção que falhou; gasta cota
    @PostMapping("/correction/{id}/ai-retry")
    public ResponseEntity<EssayCorrectionDetailDTO> retryAi(@PathVariable UUID id) {
        return ResponseEntity.accepted().body(correctionService.retryAi(id));
    }

    // Fila de correções; o recorte por papel (turmas do professor ou instituição) é feito no backend
    @GetMapping("/correction")
    public ResponseEntity<List<EssayCorrectionSummaryDTO>> findCorrections(
            @RequestParam(required = false) EssayReviewStatus reviewStatus,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(reviewService.findQueue(reviewStatus, search));
    }

    @GetMapping("/correction/{id}")
    public ResponseEntity<EssayCorrectionDetailDTO> findCorrectionById(@PathVariable UUID id) {
        return ResponseEntity.ok(reviewService.findById(id));
    }

    @PostMapping("/correction/{id}/review-request")
    public ResponseEntity<EssayCorrectionDetailDTO> requestReview(@PathVariable UUID id) {
        return ResponseEntity.ok(reviewService.requestReview(id));
    }

    // O aluno desiste da correção do professor que marcou no envio (após uma falha da IA)
    @DeleteMapping("/correction/{id}/review-request")
    public ResponseEntity<EssayCorrectionDetailDTO> declineReview(@PathVariable UUID id) {
        return ResponseEntity.ok(reviewService.declineReview(id));
    }

    @PutMapping("/correction/{id}/review")
    public ResponseEntity<EssayCorrectionDetailDTO> review(
            @PathVariable UUID id,
            @Valid @RequestBody EssayTeacherReviewRequestDTO dto
    ) {
        return ResponseEntity.ok(reviewService.review(id, dto));
    }
}
