package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayAiCorrectionRequestDTO;
import com.schoolar.lynx.domain.dto.EssayAiCorrectionResponseDTO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Chama a Lambda que monta o prompt e consulta o modelo. A resposta não é confiável
 * e deve passar pelo EssayAiResponseValidator antes de ser usada.
 */
@Service
public class EssayCorrectionAiClient {

    private final RestClient restClient;
    private final String correctionUrl;

    public EssayCorrectionAiClient(
            @Qualifier("essayCorrectionRestClient") RestClient restClient,
            @Value("${integration.essay-correction-ai}") String correctionUrl
    ) {
        this.restClient = restClient;
        this.correctionUrl = correctionUrl;
    }

    public EssayAiCorrectionResponseDTO correct(EssayAiCorrectionRequestDTO request) {
        try {
            EssayAiCorrectionResponseDTO response = restClient.post()
                    .uri(correctionUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(EssayAiCorrectionResponseDTO.class);

            if (response == null) {
                throw badGateway();
            }
            return response;
        } catch (ResourceAccessException ex) {
            // Falha de conexão ou timeout
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Serviço de correção indisponível");
        } catch (RestClientResponseException ex) {
            // A Lambda respondeu com erro (4xx/5xx)
            throw badGateway();
        } catch (RestClientException ex) {
            // Corpo que não é o JSON esperado
            throw badGateway();
        }
    }

    private static ResponseStatusException badGateway() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Falha no serviço de correção");
    }
}
