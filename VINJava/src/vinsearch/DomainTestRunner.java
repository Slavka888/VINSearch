package vinsearch;

import vinsearch.logic.*;
import java.nio.file.*;
import java.util.*;

/** Additional boundary checks without a JDBC dependency. */
public final class DomainTestRunner {
    private static int count;
    private static void check(String id, boolean condition, String fact) {
        if (!condition) throw new AssertionError(id + ": " + fact);
        count++;
        System.out.println(id + " PASS: " + fact);
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Map<String,Object> root = (Map<String,Object>) Json.parse(Files.readString(Path.of(args.length==0 ? "data.json" : args[0])));
        List<Map<String,Object>> requests = (List<Map<String,Object>>) root.get("requests");
        Map<String,Object> r = requests.get(0);
        r.put("vehicle_id", null);
        r.put("vin", "  wvwzzz1jzxw000001  ");
        r.put("part_group", "  фильтр  ");
        DataStore data = new DataStore(root);
        var processor = new RequestProcessor(data, new PriceFirstRule());
        var reply = processor.prepareReply("R-001");
        check("U-01", reply instanceof ReviewReply, reply.getStatus());
        Catalog catalog = new Catalog(data);
        var parts = catalog.findCompatibleParts("V-001", "фильтр");
        check("U-02", parts.stream().map(p -> p.part().getArticle()).toList().equals(List.of("DEMO-F101","DEMO-F102")), parts.stream().map(p -> p.part().getArticle()).toList().toString());
        check("U-03", catalog.findCompatibleParts("V-001", "щетка стеклоочистителя").isEmpty(), "0 compatible parts");
        var ranker = new OfferRanker(new PriceFirstRule());
        var offers = ranker.rankOffers(parts,data.getOffers()).stream().map(Offer::getOfferId).toList();
        check("U-04", offers.equals(List.of("O-002","O-001")), offers.toString());
        check("U-05", ranker.rankOffers(List.of(),data.getOffers()).isEmpty(), "0 offers for empty input");
        r.put("vin", "WVWZZZ1JZXW000099");
        check("U-06", new RequestProcessor(new DataStore(root),new PriceFirstRule()).prepareReply("R-001").getStatus().equals("unavailable"), "unknown VIN: unavailable");
        r.put("vin", "WVWZZZ1JZXW000001"); r.put("part_group", " ");
        check("U-07", new RequestProcessor(new DataStore(root),new PriceFirstRule()).prepareReply("R-001").getStatus().equals("clarification"), "blank group: clarification");
        List<Map<String,Object>> analogs = (List<Map<String,Object>>)root.get("analogs");
        analogs.get(0).put("verified",false);
        check("U-08", new RequestProcessor(new DataStore(root),new PriceFirstRule()).prepareReply("R-004").getStatus().equals("unavailable"), "unverified analog excluded");
        System.out.println("OK: " + count + " additional checks passed");
    }
}
