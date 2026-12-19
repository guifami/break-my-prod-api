package io.breakmyprod.agent.infrastructure.support;

import io.breakmyprod.agent.application.knowledge.TextTerms;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/** Deterministic embeddings: texts that share words are close. Avoids downloading a model in tests. */
public class BagOfWordsEmbedding implements EmbeddingModel {

    private static final int SIZE = 256;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> texts = request.getInstructions();
        return new EmbeddingResponse(IntStream.range(0, texts.size())
                .mapToObj(index -> new Embedding(vector(texts.get(index)), index))
                .toList());
    }

    @Override
    public float[] embed(Document document) {
        return vector(document.getText());
    }

    private static float[] vector(String text) {
        float[] vector = new float[SIZE];
        vector[0] = 0.01f;
        TextTerms.of(text).forEach(term -> vector[Math.floorMod(term.hashCode(), SIZE)] += 1);
        return vector;
    }
}
