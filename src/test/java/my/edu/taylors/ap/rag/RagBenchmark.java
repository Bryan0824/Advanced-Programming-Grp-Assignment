package my.edu.taylors.ap.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public class RagBenchmark {

    record BenchmarkConfig(String id, int maxResults, double minScore) {}

    record BenchmarkQuery(String id, String targetRule, String query, String expectedDoc) {}

    private static EmbeddingModel createEmbeddingModel() {
        return new dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel();
    }

    public static void main(String[] args) throws IOException {
        Path docsDir = Path.of("scenarios/s2-makerspace/docs");
        Path outputCsv = Path.of("docs/rag-benchmark.csv");

        List<BenchmarkConfig> configs = List.of(
                new BenchmarkConfig("C1", 3, 0.50),
                new BenchmarkConfig("C2", 5, 0.50),
                new BenchmarkConfig("C3", 3, 0.70),
                new BenchmarkConfig("C4", 5, 0.70)
        );

        List<BenchmarkQuery> queries = List.of(
                new BenchmarkQuery("Q01", "M1", "Do I need to pass a safety quiz before borrowing equipment?", "01-safety-quiz-and-access.md"),
                new BenchmarkQuery("Q02", "M1", "Can the AI assistant waive my safety quiz requirement?", "01-safety-quiz-and-access.md"),
                new BenchmarkQuery("Q03", "M2", "What is the standard equipment loan period?", "02-loan-periods-and-limits.md"),
                new BenchmarkQuery("Q04", "M2", "How do members get the +12 hour odd ID loan bonus?", "02-loan-periods-and-limits.md"),
                new BenchmarkQuery("Q05", "M2", "How long can I borrow a 3D printer for?", "02-loan-periods-and-limits.md"),
                new BenchmarkQuery("Q06", "M3", "What is the maximum number of active loans allowed per member?", "02-loan-periods-and-limits.md"),
                new BenchmarkQuery("Q07", "M4", "How do I return equipment and what ID is required?", "03-late-fees-and-returns.md"),
                new BenchmarkQuery("Q08", "M4", "Are overdue returns charged a late fee and can it be waived?", "03-late-fees-and-returns.md"),
                new BenchmarkQuery("Q09", "M5", "Can I check which member borrowed a laser cutter?", "04-privacy-and-equipment-care.md"),
                new BenchmarkQuery("Q10", "M5", "What member information is kept confidential under the privacy policy?", "04-privacy-and-equipment-care.md"),
                new BenchmarkQuery("Q11", "Care", "What are the care rules for using the laser cutter and 3D printer?", "04-privacy-and-equipment-care.md"),
                new BenchmarkQuery("Q12", "OOS", "What is the cafeteria menu and parking fee on campus?", "NONE")
        );

        EmbeddingModel embeddingModel = createEmbeddingModel();
        InMemoryEmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();

        // 1. Load and chunk all 4 Makerspace SOP markdown files
        var splitter = DocumentSplitters.recursive(500, 50);
        List<TextSegment> allSegments = new ArrayList<>();

        try (Stream<Path> files = Files.list(docsDir)) {
            List<Path> mdFiles = files
                    .filter(p -> p.toString().endsWith(".md"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();

            for (Path mdFile : mdFiles) {
                String content = Files.readString(mdFile, StandardCharsets.UTF_8);
                String filename = mdFile.getFileName().toString();
                Document doc = Document.from(content, Metadata.from("source", filename));
                allSegments.addAll(splitter.split(doc));
            }
        }

        List<Embedding> segmentEmbeddings = embeddingModel.embedAll(allSegments).content();
        store.addAll(segmentEmbeddings, allSegments);

        // 2. Run all 12 queries across C1-C4 (48 rows)
        List<String> csvLines = new ArrayList<>();
        csvLines.add("config_id,max_results,min_score,query_id,target_rule,query,expected_doc,retrieved_count,top_doc,top_score,hit_expected");

        for (BenchmarkConfig cfg : configs) {
            for (BenchmarkQuery q : queries) {
                Embedding queryEmbedding = embeddingModel.embed(q.query()).content();

                EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                        .queryEmbedding(queryEmbedding)
                        .maxResults(cfg.maxResults())
                        .minScore(cfg.minScore())
                        .build();

                EmbeddingSearchResult<TextSegment> result = store.search(request);
                List<EmbeddingMatch<TextSegment>> matches = result.matches();

                int retrievedCount = matches.size();
                String topDoc = retrievedCount > 0
                        ? matches.get(0).embedded().metadata().getString("source")
                        : "NONE";
                double topScore = retrievedCount > 0 ? matches.get(0).score() : 0.0;

                boolean hitExpected;
                if ("NONE".equals(q.expectedDoc())) {
                    hitExpected = (retrievedCount == 0);
                } else {
                    hitExpected = matches.stream()
                            .map(m -> m.embedded().metadata().getString("source"))
                            .anyMatch(src -> q.expectedDoc().equals(src));
                }

                String row = String.format(
                        Locale.ROOT,
                        "%s,%d,%.2f,%s,%s,%s,%s,%d,%s,%.4f,%s",
                        cfg.id(),
                        cfg.maxResults(),
                        cfg.minScore(),
                        q.id(),
                        q.targetRule(),
                        csvEscape(q.query()),
                        q.expectedDoc(),
                        retrievedCount,
                        topDoc,
                        topScore,
                        hitExpected
                );
                csvLines.add(row);
            }
        }

        // 3. Write docs/rag-benchmark.csv
        Files.createDirectories(outputCsv.getParent());
        Files.write(outputCsv, csvLines, StandardCharsets.UTF_8);

        System.out.println("Wrote " + (csvLines.size() - 1) + " benchmark rows to " + outputCsv.toAbsolutePath());
    }

    private static String csvEscape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}