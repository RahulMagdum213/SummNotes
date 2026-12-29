
package com.summary.notes.service;

import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Service
public class GeminiService {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api.key}")
    private String apiKey;

    public GeminiService(ObjectMapper objectMapper) {

        this.objectMapper = objectMapper;

        this.webClient = WebClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .build();
    }

    public String summarize(String text) {

        String prompt = """
                Summarize the following text clearly and concisely.
                Keep the important information.
                Do not add information that is not present in the text.
                Return only the summary. Do not write headings such as "Summary:".

                Text:
                """ + text;

        // Create request body safely
        Map<String, Object> requestBody = Map.of(
                "model", "gemini-3.6-flash",
                "input", prompt
        );

        try {

            // Send request to Gemini
            String response = webClient.post()
                    .uri("/v1beta/interactions")
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            System.out.println("Gemini response: " + response);

            // Parse JSON response
            JsonNode root = objectMapper.readTree(response);

            // Find model output step
            JsonNode steps = root.path("steps");

            for (JsonNode step : steps) {

                if ("model_output".equals(step.path("type").asText())) {

                    JsonNode content = step.path("content");

                    for (JsonNode item : content) {

                        if ("text".equals(item.path("type").asText())) {

                            return item.path("text").asText();
                        }
                    }
                }
            }

            throw new RuntimeException(
                    "No text output found in Gemini response."
            );

        } catch (WebClientResponseException e) {

            System.err.println("Gemini API Status: "
                    + e.getStatusCode());

            System.err.println("Gemini API Error Body: "
                    + e.getResponseBodyAsString());

            throw new RuntimeException(
                    "Gemini API request failed: "
                    + e.getResponseBodyAsString(), e
            );

        } catch (Exception e) {

            e.printStackTrace();

            throw new RuntimeException(
                    "Error while generating summary: " + e.getMessage(), e
            );
        }
    }
}
