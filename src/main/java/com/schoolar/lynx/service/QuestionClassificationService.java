package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.ClassifyQuestionRequestDTO;
import com.schoolar.lynx.domain.dto.ClassifyQuestionResponseDTO;
import com.schoolar.lynx.domain.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class QuestionClassificationService {

    private final RestClient restClient;
    private final CompanyAuthorizationService authorizationService;

    @Value("${integration.classifier-ai}")
    private String classificationUrl;

    public ClassifyQuestionResponseDTO classify(ClassifyQuestionRequestDTO request) {
        authorizationService.requireInAnyCompany(Role.TEACHER);

        try {
            ClassifyQuestionResponseDTO response = restClient.post()
                    .uri(classificationUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ClassifyQuestionResponseDTO.class);

            if (response == null) {
                throw badGateway();
            }
            return response;
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Serviço de classificação indisponível"
            );
        } catch (RestClientException ex) {
            // Erro 4xx/5xx do serviço ou corpo fora do formato esperado (ex.: dificuldade inválida).
            throw badGateway();
        }
    }

    private static ResponseStatusException badGateway() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Falha no serviço de classificação");
    }
}
