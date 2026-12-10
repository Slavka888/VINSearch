package vinsearch.db;

import vinsearch.logic.*;
import java.sql.*;
import java.util.*;

/** Maps relational rows to the same domain snapshot as KT3. */
public final class JdbcRepository {
    private final Connection connection;
    public JdbcRepository(Connection connection) { this.connection = connection; }

    private List<Map<String,Object>> rows(String sql, String... params) throws SQLException {
        List<Map<String,Object>> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i=0; i<params.length; i++) ps.setString(i+1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                while (rs.next()) {
                    Map<String,Object> row = new LinkedHashMap<>();
                    for (int i=1; i<=meta.getColumnCount(); i++) {
                        Object value = rs.getObject(i);
                        if (value instanceof Timestamp ts) value = ts.toLocalDateTime().format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss"));
                        row.put(meta.getColumnLabel(i), value);
                    }
                    result.add(row);
                }
            }
        }
        return result;
    }

    public DataStore load(String requestId) throws SQLException {
        Map<String,Object> data = new HashMap<>();
        data.put("requests", rows("SELECT * FROM request WHERE request_id=? FOR UPDATE", requestId));
        data.put("customers", rows("SELECT c.* FROM customer c JOIN request r USING(customer_id) WHERE r.request_id=?", requestId));
        data.put("vehicles", rows("SELECT * FROM vehicle ORDER BY vehicle_id"));
        data.put("parts", rows("SELECT * FROM part ORDER BY part_id"));
        data.put("compatibilities", rows("SELECT * FROM compatibility ORDER BY compatibility_id"));
        data.put("analogs", rows("SELECT * FROM analog ORDER BY analog_id"));
        data.put("suppliers", rows("SELECT * FROM supplier ORDER BY supplier_id"));
        data.put("offers", rows("SELECT * FROM offer ORDER BY offer_id"));
        data.put("selections", rows("SELECT * FROM selection WHERE request_id=? ORDER BY selection_id", requestId));
        return new DataStore(data);
    }

    private void execute(String sql, String... params) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i=0; i<params.length; i++) ps.setString(i+1, params[i]);
            ps.executeUpdate();
        }
    }

    /** The transaction is controlled by the service; confirmed rows are never overwritten. */
    public void saveReview(String requestId, ReviewReply reply) throws SQLException {
        execute("UPDATE request SET vehicle_id=(SELECT vehicle_id FROM vehicle WHERE vin=?) WHERE request_id=? AND vehicle_id IS NULL", reply.getVin(), requestId);
        execute("DELETE FROM selection WHERE request_id=? AND NOT confirmed", requestId);
        for (Map<String,Object> choice : reply.getChoices()) {
            String reason = (Boolean.TRUE.equals(choice.get("is_analog")) ? "Проверенный аналог: " : "Совместимая деталь: ")
                    + choice.get("basis") + "; требуется подтверждение менеджером";
            execute("INSERT INTO selection(selection_id,request_id,offer_id,confirmed,reason) VALUES (?,?,?,false,?) ON CONFLICT(request_id,offer_id) DO NOTHING",
                    UUID.randomUUID().toString(),requestId,(String)choice.get("offer_id"),reason);
        }
    }
}
