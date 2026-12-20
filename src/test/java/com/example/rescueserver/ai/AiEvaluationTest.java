package com.example.rescueserver.ai;

import com.example.rescueserver.assistant.AssistantDecision;
import com.example.rescueserver.assistant.AssistantEngine;
import com.example.rescueserver.assistant.AssistantInput;
import com.example.rescueserver.assistant.AssistantPostProcessor;
import com.example.rescueserver.assistant.AssistantPromptBuilder;
import com.example.rescueserver.assistant.AssistantProperties;
import com.example.rescueserver.assistant.EmbeddingRetriever;
import com.example.rescueserver.assistant.FallbackAssistant;
import com.example.rescueserver.assistant.FallbackRetriever;
import com.example.rescueserver.assistant.KeywordRetriever;
import com.example.rescueserver.assistant.KnowledgeBase;
import com.example.rescueserver.assistant.KnowledgeRetriever;
import com.example.rescueserver.assistant.PiiMasker;
import com.example.rescueserver.assistant.dto.ChatMessageDto;
import com.example.rescueserver.assistant.dto.ChatRole;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

/**
 * Chương trình đánh giá bộ phân loại trên {@code ai-eval/incidents.csv} — <b>không</b> chạy trong {@code ./mvnw test}
 * mặc định. Chạy: {@code ./mvnw test -Peval} (phần {@code test}, ghi {@code ai-eval/report.md}) hoặc
 * {@code ./mvnw test -Peval -Deval.split=dev} khi chỉnh luật (ghi vào {@code ai-eval/dev/}).
 *
 * <p>Đo ba bộ: (a) luật; (b) LLM thuần — chỉ khi có {@code AI_API_KEY}, giãn {@code eval.llm.delay-ms} (mặc định
 * 4500 ms) giữa các lời gọi để không vượt hạn mức free tier, lỗi tính là lỗi (không fallback); (c) chuỗi như
 * form cũ {@code Fallback(LLM, luật)} (không cache); (d) đường chat của trợ lý AI (P14). Chọn bộ bằng
 * {@code -Deval.runs=rule,chat} để tiết kiệm hạn mức.
 */
@Tag("eval")
class AiEvaluationTest {

    private static final Path DATASET = Path.of("..", "ai-eval", "incidents.csv");
    /** Bằng giá trị mặc định {@code app.ai.low-confidence-threshold}. */
    private static final double LOW_CONFIDENCE_THRESHOLD = 0.6;

    record Sample(int id, String split, VehicleType vehicleType, String description, IncidentCategory category,
                  Urgency urgency, String style) {
    }

    record Prediction(Sample sample, ClassificationResult result, String error, long latencyMs) {

        boolean categoryCorrect() {
            return result != null && result.category() == sample.category();
        }

        boolean urgencyCorrect() {
            return result != null && result.urgency() == sample.urgency();
        }
    }

    record Run(String name, String title, List<Prediction> predictions) {
    }

    @Test
    void evaluate() throws Exception {
        String split = System.getProperty("eval.split", "test").isBlank() ? "test" : System.getProperty("eval.split");
        List<Sample> samples = loadDataset().stream().filter(s -> s.split().equals(split)).toList();
        assertThat(samples).as("Không có mẫu nào thuộc phần " + split).isNotEmpty();

        Properties env = loadEnv();
        String apiKey = env.getProperty("AI_API_KEY", "").trim();
        String model = env.getProperty("AI_MODEL", "").trim();
        long delayMs = Long.parseLong(System.getProperty("eval.llm.delay-ms", "4500"));

        Set<String> wanted = Set.of(System.getProperty("eval.runs", "rule,llm,chain,chat").split(","));
        RuleBasedIncidentClassifier rule = new RuleBasedIncidentClassifier();
        List<Run> runs = new ArrayList<>();
        runs.add(new Run("rule", "Luật từ khoá (RULE)", runAll(rule, samples, 0)));

        if (!apiKey.isEmpty() && !model.isEmpty()) {
            AiProperties props = new AiProperties("gemini", apiKey, model, null,
                    env.getProperty("AI_THINKING_LEVEL", ""), null, null, null, null, null);
            JsonMapper mapper = JsonMapper.builder().build();
            LlmClient client = new GeminiLlmClient(RestClient.builder().requestFactory(AiConfig.requestFactory(props)),
                    mapper, props.baseUrl(), apiKey, model, props.thinkingLevel());
            IncidentClassifier llm = new LlmIncidentClassifier(new PromptBuilder(), client,
                    new LlmResultPostProcessor(mapper));
            if (wanted.contains("llm")) {
                runs.add(new Run("llm", "LLM thuần — form cũ (" + model + ")", runAll(llm, samples, delayMs)));
            }
            if (wanted.contains("chain")) {
                runs.add(new Run("chain", "Chuỗi form cũ Fallback(LLM, luật)",
                        runAll(new FallbackIncidentClassifier(llm, rule), samples, delayMs)));
            }
            if (wanted.contains("chat")) {
                runs.add(new Run("chat", "Trợ lý AI — đường chat production (tin đầu = mô tả)",
                        runAll(chatPath(props, env, mapper, client, rule), samples, delayMs)));
            }
        }

        Path outDir = split.equals("test") ? Path.of("..", "ai-eval") : Path.of("..", "ai-eval", split);
        Files.createDirectories(outDir);
        for (Run run : runs) {
            writePredictions(outDir.resolve("predictions-" + run.name() + ".csv"), run);
        }
        Files.writeString(outDir.resolve("report.md"), report(split, samples, runs, model), StandardCharsets.UTF_8);
    }

    /**
     * Phân loại qua đúng pipeline của trợ lý AI ({@link AssistantEngine}: truy xuất embedding → từ khoá, một lời gọi
     * LLM, hậu xử lý, chế độ cơ bản khi lỗi) — mỗi mô tả là tin nhắn đầu tiên của một hội thoại mới.
     */
    private static IncidentClassifier chatPath(AiProperties props, Properties env, JsonMapper mapper, LlmClient client,
                                               RuleBasedIncidentClassifier rule) {
        AssistantProperties assistant = new AssistantProperties(env.getProperty("AI_EMBEDDING_MODEL", ""), null, null,
                null, null, null);
        KnowledgeBase kb = KnowledgeBase.load(KnowledgeBase.DEFAULT_LOCATION);
        EmbeddingClient embedding = new GeminiEmbeddingClient(
                RestClient.builder().requestFactory(AiConfig.requestFactory(props)), mapper, props.baseUrl(),
                props.apiKey(), assistant.embeddingModel(), assistant.embeddingDimensions());
        KnowledgeRetriever retriever = new FallbackRetriever(new EmbeddingRetriever(kb, embedding,
                assistant.minSimilarity(), assistant.indexRetryAfter(), java.time.Clock.systemUTC()),
                new KeywordRetriever(kb));
        AssistantEngine engine = new AssistantEngine(retriever, new AssistantPromptBuilder(),
                new AssistantPostProcessor(mapper), new FallbackAssistant(rule, LOW_CONFIDENCE_THRESHOLD), rule, client,
                assistant.topK());
        return input -> {
            AssistantDecision d = engine.answer(new AssistantInput(List.of(new ChatMessageDto(ChatRole.USER,
                    PiiMasker.mask(input.description()))), input.vehicleType())).decision();
            return new ClassificationResult(d.category(), d.urgency(), List.of(d.serviceCode()), d.confidence(),
                    "", d.source(), d.fallbackReason());
        };
    }

    // ---------------------------------------------------------------- chạy

    private static List<Prediction> runAll(IncidentClassifier classifier, List<Sample> samples, long delayMs)
            throws InterruptedException {
        List<Prediction> predictions = new ArrayList<>();
        for (int i = 0; i < samples.size(); i++) {
            if (i > 0 && delayMs > 0) {
                Thread.sleep(delayMs);
            }
            Sample sample = samples.get(i);
            long start = System.nanoTime();
            ClassificationResult result = null;
            String error = null;
            try {
                result = classifier.classify(new ClassificationInput(sample.description(), sample.vehicleType()));
            } catch (LlmUnavailableException e) {
                error = e.reason().name();
            } catch (RuntimeException e) {
                error = FallbackReason.UNEXPECTED_ERROR.name();
            }
            predictions.add(new Prediction(sample, result, error, (System.nanoTime() - start) / 1_000_000));
        }
        return predictions;
    }

    // ---------------------------------------------------------------- báo cáo

    private static String report(String split, List<Sample> samples, List<Run> runs, String model) {
        StringBuilder md = new StringBuilder();
        md.append("# Kết quả đánh giá bộ phân loại sự cố\n\n");
        md.append("- Ngày chạy: ").append(LocalDate.now()).append('\n');
        md.append("- Dữ liệu: `ai-eval/incidents.csv`, phần `").append(split).append("` — ").append(samples.size())
                .append(" mẫu (dữ liệu tổng hợp, xem `labeling-guide.md`)\n");
        md.append("- Lệnh: `./mvnw test -Peval").append(split.equals("test") ? "" : " -Deval.split=" + split)
                .append("`\n");
        if (runs.size() == 1) {
            md.append("- **LLM: chưa đo** — chưa cấu hình `AI_API_KEY` / `AI_MODEL` trong `rescueserver/.env`. "
                    + "Chuỗi production khi không có key chính là bộ luật (fallback `LLM_DISABLED`).\n");
        } else {
            md.append("- Model LLM: `").append(model).append("` (temperature 0, đầu ra JSON theo schema)\n");
        }
        md.append('\n');

        md.append("## 1. Tổng hợp\n\n");
        md.append("| Bộ phân loại | Accuracy loại | Macro-F1 | Accuracy mức khẩn cấp | Recall CRITICAL | "
                + "Sai mà tự tin (≥ ngưỡng) | Độ trễ TB (ms) | p95 (ms) | Lỗi | Fallback |\n");
        md.append("|---|---|---|---|---|---|---|---|---|---|\n");
        for (Run run : runs) {
            List<Prediction> p = run.predictions();
            md.append("| ").append(run.title())
                    .append(" | ").append(pct(count(p, Prediction::categoryCorrect), p.size()))
                    .append(" | ").append(fmt(macroF1(p)))
                    .append(" | ").append(pct(count(p, Prediction::urgencyCorrect), p.size()))
                    .append(" | ").append(criticalRecall(p))
                    .append(" | ").append(pct(count(p, x -> x.result() != null && !x.categoryCorrect()
                            && x.result().confidence() >= LOW_CONFIDENCE_THRESHOLD), p.size()))
                    .append(" | ").append(Math.round(p.stream().mapToLong(Prediction::latencyMs).average().orElse(0)))
                    .append(" | ").append(p95(p))
                    .append(" | ").append(pct(count(p, x -> x.error() != null), p.size()))
                    .append(" | ").append(pct(count(p, x -> x.result() != null && x.result().fallbackReason() != null),
                            p.size()))
                    .append(" |\n");
        }
        md.append("\nRecall CRITICAL = số mẫu nhãn `CRITICAL` được dự đoán `CRITICAL` / số mẫu nhãn `CRITICAL` — "
                + "chỉ số an toàn: bỏ sót ca nguy hiểm tính mạng là lỗi nặng nhất.\n"
                + "Sai mà tự tin = đoán sai loại với độ tin cậy ≥ " + LOW_CONFIDENCE_THRESHOLD + " — những ca này app "
                + "**không** bắt người dùng tự chọn (BR-10), nên là lỗi lọt qua human-in-the-loop; các ca sai còn lại "
                + "có `lowConfidence = true`, người dùng phải tự chọn loại sự cố.\n\n");

        int section = 2;
        for (Run run : runs) {
            List<Prediction> p = run.predictions();
            md.append("## ").append(section++).append(". ").append(run.title()).append("\n\n");
            md.append("### Theo từng loại\n\n| Loại | Precision | Recall | F1 | Số mẫu |\n|---|---|---|---|---|\n");
            for (IncidentCategory c : IncidentCategory.values()) {
                double[] prf = prf(p, c);
                md.append("| ").append(c).append(" | ").append(fmt(prf[0])).append(" | ").append(fmt(prf[1]))
                        .append(" | ").append(fmt(prf[2])).append(" | ")
                        .append(count(p, x -> x.sample().category() == c)).append(" |\n");
            }
            md.append("\n### Ma trận nhầm lẫn loại sự cố (hàng = nhãn, cột = dự đoán)\n\n| Nhãn \\ Dự đoán |");
            for (IncidentCategory c : IncidentCategory.values()) {
                md.append(' ').append(c).append(" |");
            }
            md.append(" Lỗi |\n|---|").append("---|".repeat(IncidentCategory.values().length + 1)).append('\n');
            for (IncidentCategory actual : IncidentCategory.values()) {
                md.append("| **").append(actual).append("** |");
                for (IncidentCategory predicted : IncidentCategory.values()) {
                    md.append(' ').append(count(p, x -> x.sample().category() == actual && x.result() != null
                            && x.result().category() == predicted)).append(" |");
                }
                md.append(' ').append(count(p, x -> x.sample().category() == actual && x.result() == null))
                        .append(" |\n");
            }
            md.append("\n### Ma trận nhầm lẫn mức khẩn cấp (hàng = nhãn, cột = dự đoán)\n\n| Nhãn \\ Dự đoán |");
            for (Urgency u : Urgency.values()) {
                md.append(' ').append(u).append(" |");
            }
            md.append("\n|---|").append("---|".repeat(Urgency.values().length)).append('\n');
            for (Urgency actual : Urgency.values()) {
                md.append("| **").append(actual).append("** |");
                for (Urgency predicted : Urgency.values()) {
                    md.append(' ').append(count(p, x -> x.sample().urgency() == actual && x.result() != null
                            && x.result().urgency() == predicted)).append(" |");
                }
                md.append('\n');
            }
            md.append("\n### Accuracy loại theo kiểu viết\n\n| Kiểu viết | Đúng / Tổng | Accuracy |\n|---|---|---|\n");
            Map<String, List<Prediction>> byStyle = new LinkedHashMap<>();
            for (String style : List.of("co_dau", "khong_dau", "viet_tat", "sai_chinh_ta", "mo_ho", "nhieu_su_co")) {
                byStyle.put(style, p.stream().filter(x -> x.sample().style().equals(style)).toList());
            }
            byStyle.forEach((style, list) -> md.append("| ").append(style).append(" | ")
                    .append(count(list, Prediction::categoryCorrect)).append(" / ").append(list.size()).append(" | ")
                    .append(pct(count(list, Prediction::categoryCorrect), list.size())).append(" |\n"));
            Map<String, Integer> errors = new LinkedHashMap<>();
            for (Prediction x : p) {
                String reason = x.error() != null ? x.error()
                        : x.result().fallbackReason() != null ? "fallback " + x.result().fallbackReason() : null;
                if (reason != null) {
                    errors.merge(reason, 1, Integer::sum);
                }
            }
            if (!errors.isEmpty()) {
                md.append("\n### Lỗi / fallback\n\n");
                errors.forEach((k, v) -> md.append("- ").append(k).append(": ").append(v).append('\n'));
            }
            md.append('\n');
        }
        md.append("Chi tiết từng mẫu: `predictions-<bộ phân loại>.csv` cùng thư mục.\n");
        return md.toString();
    }

    private static double[] prf(List<Prediction> p, IncidentCategory c) {
        long tp = count(p, x -> x.sample().category() == c && x.result() != null && x.result().category() == c);
        long predicted = count(p, x -> x.result() != null && x.result().category() == c);
        long actual = count(p, x -> x.sample().category() == c);
        double precision = predicted == 0 ? 0 : (double) tp / predicted;
        double recall = actual == 0 ? 0 : (double) tp / actual;
        double f1 = precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
        return new double[] {precision, recall, f1};
    }

    private static double macroF1(List<Prediction> p) {
        return Arrays.stream(IncidentCategory.values()).mapToDouble(c -> prf(p, c)[2]).average().orElse(0);
    }

    private static String criticalRecall(List<Prediction> p) {
        long actual = count(p, x -> x.sample().urgency() == Urgency.CRITICAL);
        long hit = count(p, x -> x.sample().urgency() == Urgency.CRITICAL && x.urgencyCorrect());
        return hit + " / " + actual + " (" + pct(hit, actual) + ")";
    }

    private static long p95(List<Prediction> p) {
        long[] latencies = p.stream().mapToLong(Prediction::latencyMs).sorted().toArray();
        if (latencies.length == 0) {
            return 0;
        }
        int index = (int) Math.ceil(0.95 * latencies.length) - 1;
        return latencies[Math.max(0, index)];
    }

    private static long count(List<Prediction> p, java.util.function.Predicate<Prediction> predicate) {
        return p.stream().filter(predicate).count();
    }

    private static String pct(long part, long total) {
        return total == 0 ? "—" : String.format(Locale.ROOT, "%.1f%%", 100.0 * part / total);
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void writePredictions(Path file, Run run) throws IOException {
        StringBuilder csv = new StringBuilder(
                "id,style,description,category,predicted_category,urgency,predicted_urgency,confidence,source,"
                        + "fallback_reason,error,latency_ms,explanation\n");
        for (Prediction x : run.predictions()) {
            ClassificationResult r = x.result();
            csv.append(x.sample().id()).append(',').append(x.sample().style()).append(',')
                    .append(quote(x.sample().description())).append(',').append(x.sample().category()).append(',')
                    .append(r == null ? "" : r.category()).append(',').append(x.sample().urgency()).append(',')
                    .append(r == null ? "" : r.urgency()).append(',').append(r == null ? "" : fmt(r.confidence()))
                    .append(',').append(r == null ? "" : r.source()).append(',')
                    .append(r == null || r.fallbackReason() == null ? "" : r.fallbackReason()).append(',')
                    .append(x.error() == null ? "" : x.error()).append(',').append(x.latencyMs()).append(',')
                    .append(r == null ? "" : quote(r.explanation())).append('\n');
        }
        Files.writeString(file, csv.toString(), StandardCharsets.UTF_8);
    }

    // ---------------------------------------------------------------- đọc dữ liệu

    static List<Sample> loadDataset() throws IOException {
        List<String> lines = Files.readAllLines(DATASET, StandardCharsets.UTF_8);
        List<Sample> samples = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            if (line.isBlank()) {
                continue;
            }
            List<String> f = parseCsvLine(line);
            samples.add(new Sample(Integer.parseInt(f.get(0)), f.get(1), VehicleType.valueOf(f.get(2)), f.get(3),
                    IncidentCategory.valueOf(f.get(4)), Urgency.valueOf(f.get(5)), f.get(6)));
        }
        return samples;
    }

    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (quoted) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else if (ch == '"') {
                    quoted = false;
                } else {
                    current.append(ch);
                }
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /** Biến môi trường thật ưu tiên hơn file {@code rescueserver/.env}. */
    private static Properties loadEnv() throws IOException {
        Properties props = new Properties();
        Path file = Path.of(".env");
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
        }
        for (String key : List.of("AI_API_KEY", "AI_MODEL", "AI_THINKING_LEVEL")) {
            String value = System.getenv(key);
            if (value != null && !value.isBlank()) {
                props.setProperty(key, value);
            }
        }
        return props;
    }
}
