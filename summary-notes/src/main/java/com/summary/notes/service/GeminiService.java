
package com.summary.notes.service;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Service
public class GeminiService {

    private final WebClient webClient;

    @Value("${gemini.api.key}")
    private String apiKey;

    public GeminiService() {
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

        // Create Gemini request body
        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(
                                Map.of("text", prompt)
                        ))
                )
        );

        try {

            // Send request to Gemini
            String response = webClient.post()
                    .uri("/v1beta/models/gemini-3.5-flash-lite:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // Parse Gemini JSON response
            JsonParser parser = JsonParserFactory.getJsonParser();

            Map<String, Object> json = parser.parseMap(response);

            // Get candidates
            List<?> candidates = (List<?>) json.get("candidates");

            if (candidates == null || candidates.isEmpty()) {
                throw new RuntimeException("Gemini returned no candidates.");
            }

            // Get first candidate
            Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);

            // Get content
            Map<?, ?> content = (Map<?, ?>) candidate.get("content");

            // Get parts
            List<?> parts = (List<?>) content.get("parts");

            if (parts == null || parts.isEmpty()) {
                throw new RuntimeException("Gemini returned no text.");
            }

            // Get generated summary
            Map<?, ?> firstPart = (Map<?, ?>) parts.get(0);

            return firstPart.get("text").toString();

        } catch (WebClientResponseException e) {

            System.err.println("Gemini API Status: " + e.getStatusCode());
            System.err.println("Gemini API Error: " + e.getResponseBodyAsString());

            throw new RuntimeException(
                    "Gemini API request failed: " + e.getResponseBodyAsString(), e
            );
        }
    }
}
