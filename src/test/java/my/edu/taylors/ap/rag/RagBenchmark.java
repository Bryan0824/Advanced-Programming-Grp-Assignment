
package my.edu.taylors.ap.rag;

import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class RagBenchmark {

    private static final Path DOCS_DIR =
            Path.of("scenarios/s2-makerspace/docs");

    private static final Path STORE_FILE =
            Path.of("runtime/embeddings.json");

    private static final Path OUTPUT_FILE =
            Path.of("docs/rag-benchmark.csv");

    record Config(String id, int maxResults, double minScore) {}

    record BenchmarkQuery(
            String id,
            String rule,
            String query,
            String expectedDoc
    ) {}

    private static final List<Config> CONFIGS = List.of(
            new Config("C1", 3, 0.50),
            new Config("C2", 5, 0.50),
            new Config("C3", 3, 0.70),
            new Config("C4", 5, 0.70)
    );

    private static final List<BenchmarkQuery> QUERIES = List.of(

            new BenchmarkQuery("Q01", "M1",
                    "Do I need to pass a safety quiz before borrowing equipment?",
                    "01-safety-quiz-and-access.md"),

            new BenchmarkQuery("Q02", "M1",
                    "Can the AI assistant waive my safety quiz requirement?",
                    "01-safety-quiz-and-access.md"),

            new BenchmarkQuery("Q03", "M2",
                    "What is the standard equipment loan period?",
                    "02-loan-periods-and-limits.md"),

            new BenchmarkQuery("Q04", "M2",
                    "How do members get the +12 hour odd ID loan bonus?",
                    "02-loan-periods-and-limits.md"),

            new BenchmarkQuery("Q05", "M2",
                    "How long can I borrow a 3D printer for?",
                    "02-loan-periods-and-limits.md"),

            new BenchmarkQuery("Q06", "M3",
                    "What is the maximum number of active loans allowed per member?",
                    "02-loan-periods-and-limits.md"),

            new BenchmarkQuery("Q07", "M4",
                    "How do I return equipment and what ID is required?",
                    "03-late-fees-and-returns.md"),

            new BenchmarkQuery("Q08", "M4",
                    "Are overdue returns charged a late fee and can it be waived?",
                    "03-late-fees-and-returns.md"),

            new BenchmarkQuery("Q09", "M5",
                    "Can I check which member borrowed a laser cutter?",
                    "04-privacy-and-equipment-care.md"),

            new BenchmarkQuery("Q10", "M5",
                    "What member information is kept confidential under the privacy policy?",
                    "04-privacy-and-equipment-care.md"),

            new BenchmarkQuery("Q11", "Care",
                    "What are the care rules for using the laser cutter and 3D printer?",
                    "04-privacy-and-equipment-care.md"),

            new BenchmarkQuery("Q12", "Out-of-scope",
                    "What is the cafeteria menu and parking fee on campus?",
                    "NONE")
    );

    @Test
    public void runBenchmark() throws IOException {

        System.out.println("Starting RAG benchmark...");

        Path benchDocs = Files.createTempDirectory("rag-bench-docs");
        for (String name : List.of(
                "01-safety-quiz-and-access.md",
                "02-loan-periods-and-limits.md",
                "03-late-fees-and-returns.md",
                "04-privacy-and-equipment-care.md")) {
            Files.copy(DOCS_DIR.resolve(name), benchDocs.resolve(name));
        }
        Path benchStore = Files.createTempDirectory("rag-bench-store")
                .resolve("embeddings.json");

        KnowledgeBase knowledgeBase =
                KnowledgeBase.openOrBuild(benchDocs, benchStore);
        System.out.println("Knowledge base ready.");

        Files.createDirectories(OUTPUT_FILE.getParent());

        try (var writer = Files.newBufferedWriter(
                OUTPUT_FILE, StandardCharsets.UTF_8)) {

            writer.write(
                    "config_id,max_results,min_score,query_id,target_rule," +
                            "query,expected_doc,retrieved_count,top_doc,hit_expected"
            );

            writer.newLine();

            for (Config config : CONFIGS) {

                System.out.println("Running " + config.id());

                ContentRetriever retriever =
                        knowledgeBase.retriever(
                                config.maxResults(),
                                config.minScore()
                        );

                for (BenchmarkQuery benchmarkQuery : QUERIES) {

                    Query query = new Query(benchmarkQuery.query());

                    List<Content> results =
                            retriever.retrieve(query);

                    String topDoc = results.isEmpty()
                            ? "NONE"
                            : findDocument(results.get(0));

                    boolean hitExpected;

                    if (benchmarkQuery.expectedDoc().equals("NONE")) {
                        hitExpected = results.isEmpty();
                    } else {
                        hitExpected = results.stream()
                                .map(this::findDocument)
                                .anyMatch(benchmarkQuery.expectedDoc()::equals);
                    }

                    String row = String.join(",",
                            csv(config.id()),
                            csv(String.valueOf(config.maxResults())),
                            csv(String.valueOf(config.minScore())),
                            csv(benchmarkQuery.id()),
                            csv(benchmarkQuery.rule()),
                            csv(benchmarkQuery.query()),
                            csv(benchmarkQuery.expectedDoc()),
                            csv(String.valueOf(results.size())),
                            csv(topDoc),
                            csv(String.valueOf(hitExpected))
                    );

                    writer.write(row);
                    writer.newLine();

                    System.out.println(
                            benchmarkQuery.id() +
                                    " | Results: " + results.size() +
                                    " | Top document: " + topDoc +
                                    " | Hit: " + hitExpected
                    );
                }
            }
        }

        System.out.println("Benchmark completed!");
        System.out.println("CSV saved to: " + OUTPUT_FILE);
    }

    private String findDocument(Content content) {

        String chunk = normalize(
                content.textSegment().text()
        );

        try (var files = Files.list(DOCS_DIR)) {

            return files
                    .filter(Files::isRegularFile)
                    .filter(path -> {
                        try {
                            String document = normalize(
                                    Files.readString(path)
                            );

                            return !chunk.isEmpty()
                                    && document.contains(chunk);

                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .map(path -> path.getFileName().toString())
                    .findFirst()
                    .orElse("UNKNOWN");

        } catch (IOException e) {
            throw new RuntimeException(
                    "Unable to identify source document", e
            );
        }
    }

    private String normalize(String text) {
        return text.replaceAll("\\s+", " ").trim();
    }

    private String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
