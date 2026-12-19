package io.breakmyprod.agent.infrastructure.adapter.out.knowledge;

import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.web.client.RestClient;

/**
 * Embeddings from any OpenAI-compatible API. Spring AI's own client refuses answers without {@code usage},
 * which some of these APIs leave out.
 */
public class HostedEmbeddingModel implements EmbeddingModel {

    private final RestClient http;
    private final String model;

    private record Input(String model, List<String> input) {
    }

    private record Output(List<Item> data) {
    }

    private record Item(int index, float[] embedding) {
    }

    public HostedEmbeddingModel(RestClient.Builder builder, String baseUrl, String apiKey, String model) {
        this.http = builder.baseUrl(baseUrl)
                .defaultHeaders(headers -> headers.setBearerAuth(apiKey))
                .build();
        this.model = model;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        Output output = http.post().uri("/embeddings")
                .body(new Input(model, request.getInstructions()))
                .retrieve()
                .requiredBody(Output.class);
        return new EmbeddingResponse(output.data().stream()
                .map(item -> new Embedding(item.embedding(), item.index()))
                .toList());
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText());
    }
}
