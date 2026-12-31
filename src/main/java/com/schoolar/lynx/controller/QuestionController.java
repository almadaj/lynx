package com.schoolar.lynx.controller;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.Difficulty;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.QuestionAuthorFilter;
import com.schoolar.lynx.domain.enums.QuestionType;
import com.schoolar.lynx.service.QuestionClassificationService;
import com.schoolar.lynx.service.QuestionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/question")
public class QuestionController {
    @Autowired
    private final QuestionService service;

    @Autowired
    private final QuestionClassificationService classificationService;

    @PostMapping
    public ResponseEntity<QuestionResponseDTO> create(@Valid @RequestBody RegisterQuestionDTO question){
        return ResponseEntity.ok(service.create(question));
    }

    @GetMapping("/{id}")
    public ResponseEntity<QuestionResponseDTO> findById(@PathVariable UUID id){
        return ResponseEntity.ok(service.findById(id));
    }

    @GetMapping("/{id}/alternatives")
    public ResponseEntity<List<AlternativesResponseDTO>> findAlternativesById(@PathVariable UUID id){
        return ResponseEntity.ok(service.findAlternatives(id));
    }

    @PostMapping("/{id}/alternatives")
    public ResponseEntity<Void> addAlternativeToQuestion(@PathVariable UUID id, @RequestBody List<RegisterAlternativeDTO> dto){
        service.addAlternativesToQuestion(id, dto);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public ResponseEntity<PageResponseDTO<QuestionResponseDTO>> findAll(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) QuestionType questionType,
            @RequestParam(required = false) Language language,
            @RequestParam(required = false) Integer privacy,
            @RequestParam(required = false) QuestionAuthorFilter author,
            @PageableDefault(
                    page = 0,
                    size = 10,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {
        return ResponseEntity.ok(
                PageResponseDTO.from(
                        service.findAll(
                                search,
                                difficulty,
                                questionType,
                                language,
                                privacy,
                                author,
                                pageable
                        )
                )
        );
    }

    @PostMapping("/classify")
    public ResponseEntity<ClassifyQuestionResponseDTO> classify(@Valid @RequestBody ClassifyQuestionRequestDTO question){
        return ResponseEntity.ok(classificationService.classify(question));
    }

    @PutMapping("/{id}")
    public ResponseEntity<QuestionResponseDTO> update(@PathVariable UUID id,
                                                      @Valid @RequestBody UpdateQuestionDTO question){
        return ResponseEntity.ok(service.update(id, question));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id){
        ResponseEntity.ok(service.delete(id));
        return ResponseEntity.noContent().build();
    }
}
