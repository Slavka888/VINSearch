package vinsearch;
import vinsearch.logic.*;

import java.nio.file.Path;
import java.nio.file.Files;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
/** No external test framework: executable integration and algorithm checks. */
public final class TestRunner {
    private static int tests;
    private static void check(boolean ok, String message) {
        tests++;
        if (!ok) throw new AssertionError(message);
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Path path = Path.of(args.length == 0 ? "data.json" : args[0]);
        DataStore data = DataStore.load(path);
        RequestProcessor processor = new RequestProcessor(data, new PriceFirstRule());
        Map<String,Object> a = processor.prepareReply("R-001").asMap();
        check("review".equals(a.get("status")), "R-001 review");
        List<Map<String,Object>> choices = (List<Map<String,Object>>)a.get("choices");
        check(choices.size() == 2, "R-001 has 2 offers");
        check("DEMO-F102".equals(choices.get(0).get("article")), "R-001 cheaper first");
        check(((Number)choices.get(0).get("price")).intValue() == 1100, "R-001 price 1100");
        check("clarification".equals(processor.prepareReply("R-002").getStatus()), "R-002 validation");
        check("unavailable".equals(processor.prepareReply("R-003").getStatus()), "R-003 unavailable");
        Map<String,Object> d = processor.prepareReply("R-004").asMap();
        check("review".equals(d.get("status")), "R-004 review");
        List<Map<String,Object>> analogs = (List<Map<String,Object>>)d.get("choices");
        check(analogs.size() == 1 && Boolean.TRUE.equals(analogs.get(0).get("is_analog")), "R-004 analog only");
        check("DEMO-D202".equals(analogs.get(0).get("article")), "R-004 article");
        check("error".equals(processor.prepareReply("R-404").getStatus()), "Unknown request");
        RequestProcessor fastest = new RequestProcessor(data, new FastestFirstRule());
        List<Map<String,Object>> fast = (List<Map<String,Object>>)fastest.prepareReply("R-001").asMap().get("choices");
        check("DEMO-F101".equals(fast.get(0).get("article")), "Alternative strategy prefers delivery");
        check(data.getSelections().isEmpty(), "Empty selections represented by model entity");

        // Регрессионный тест по замечанию #1: пробелы вокруг VIN и группы
        // не меняют найденные предложения и вывод для менеджера.
        String originalJson = Files.readString(path);
        @SuppressWarnings("unchecked")
        Map<String, Object> root = (Map<String, Object>) Json.parse(originalJson);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> requests = (List<Map<String, Object>>) root.get("requests");
        Map<String, Object> firstRequest = requests.stream()
                .filter(r -> "R-001".equals(r.get("request_id")))
                .findFirst().orElseThrow();
        String originalVin = (String) firstRequest.get("vin");
        String originalGroup = (String) firstRequest.get("part_group");
        firstRequest.put("vin", "  " + originalVin.toLowerCase(java.util.Locale.ROOT) + "  ");
        firstRequest.put("part_group", "  " + originalGroup + "  ");
        Path temporaryData = Files.createTempFile("vinsearch-review-", ".json");
        try {
            Files.writeString(temporaryData, Json.stringify(root));
            DataStore normalizedData = DataStore.load(temporaryData);
            Map<String, Object> normalizedReply = new RequestProcessor(normalizedData, new PriceFirstRule())
                    .prepareReply("R-001").asMap();
            check("review".equals(normalizedReply.get("status")), "Trimmed VIN resolves vehicle");
            check(a.equals(normalizedReply), "Trimmed VIN and part group yield identical reply");

            // Регрессионный тест по замечанию #2: дробная цена не усекaется.
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> offers = (List<Map<String, Object>>) root.get("offers");
            offers.get(0).put("price", new BigDecimal("1200.75"));
            Files.writeString(temporaryData, Json.stringify(root));
            try {
                DataStore.load(temporaryData);
                check(false, "Fractional price must not be truncated");
            } catch (IllegalArgumentException ex) {
                check(ex.getMessage().contains("price"), "Invalid price error names the field");
            }

            offers.get(0).put("price", new BigDecimal("2147483648"));
            Files.writeString(temporaryData, Json.stringify(root));
            try {
                DataStore.load(temporaryData);
                check(false, "Overflowing price must not be truncated");
            } catch (IllegalArgumentException ex) {
                check(ex.getMessage().contains("price"), "Overflow price error names the field");
            }
        } finally {
            Files.deleteIfExists(temporaryData);
        }
        System.out.println("OK: " + tests + " tests passed");
    }
}
