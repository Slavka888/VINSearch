package vinsearch.db;
import java.sql.*;
import vinsearch.interfaces.OfferSortRule;
import vinsearch.logic.*;

/** Atomic read, business logic and draft persistence. */
public final class JdbcRequestService {
    public Reply process(String requestId, OfferSortRule rule) throws SQLException {
        try (Connection connection = Database.connect()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            try {
                JdbcRepository repository = new JdbcRepository(connection);
                Reply reply = new RequestProcessor(repository.load(requestId), rule).prepareReply(requestId);
                if (reply instanceof ReviewReply review) repository.saveReview(requestId, review);
                connection.commit();
                return reply;
            } catch (SQLException | RuntimeException error) {
                try { connection.rollback(); } catch (SQLException rollbackError) { error.addSuppressed(rollbackError); }
                throw error;
            }
        }
    }
}
