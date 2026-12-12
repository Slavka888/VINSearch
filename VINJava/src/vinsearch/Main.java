package vinsearch;
import vinsearch.interfaces.OfferSortRule;
import vinsearch.logic.*;
import vinsearch.db.JdbcRequestService;
import java.sql.SQLException;
import java.util.Scanner;

/** KT4 CLI; the production path uses PostgreSQL, not JSON. */
public final class Main {
    public static void main(String[] args) {
        try {
            String request = "R-001", ranking = "price";
            if (args.length == 0) {
                Scanner scanner = new Scanner(System.in);
                System.out.print("Введите ID запроса (например R-001): ");
                String input = scanner.nextLine().trim();
                if (!input.isEmpty()) request = input;
            }
            for (int i=0; i<args.length; i++) {
                String option=args[i];
                if (++i==args.length) throw new IllegalArgumentException("Missing value: " + option);
                switch (option) {
                    case "--request" -> request=args[i];
                    case "--ranking" -> ranking=args[i];
                    default -> throw new IllegalArgumentException("Unknown option: " + option);
                }
            }
            OfferSortRule rule = switch(ranking) {
                case "price" -> new PriceFirstRule();
                case "delivery" -> new FastestFirstRule();
                default -> throw new IllegalArgumentException("--ranking must be price or delivery");
            };
            Reply reply = new JdbcRequestService().process(request, rule);
            System.out.println(Json.stringify(reply.asMap()));
        } catch (SQLException e) {
            System.err.println(
                    "Ошибка БД (SQLState=" + e.getSQLState() + "): "
                            + e.getMessage()
            );
            System.exit(2);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
