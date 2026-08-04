import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;


class ReportDAO {

    private DataSource dataSource;

    public List<ReportEntry> fetchMonthlyReport(String accountId,
                                                int month, int year)
            throws SQLException {

        List<ReportEntry> entries = new ArrayList<>();

        // FIX: conn and ps are now declared as try-with-resources resources.
        // Previously both were plain locals and were never closed, leaking one
        // pooled connection per call until the pool was exhausted.
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT * FROM report_entries " +
                     "WHERE account_id = ? AND MONTH(entry_date) = ? " +
                     "AND YEAR(entry_date) = ?"
             )) {

            ps.setString(1, accountId);
            ps.setInt(2, month);
            ps.setInt(3, year);

            // FIX: the ResultSet is opened in its own nested
            // try-with-resources. Closing a PreparedStatement does close its
            // ResultSet on a compliant driver, but declaring rs explicitly
            // guarantees the ResultSet -> PreparedStatement -> Connection
            // order required here and does not rely on driver behaviour.
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(mapRow(rs));
                }
            }

            // FIX: the return was moved inside the try block. Resources are
            // still released before the method returns, because
            // try-with-resources closes them as control leaves the block - on
            // a normal return just as on an exception.
            return entries;
        }
    }

  
    private ReportEntry mapRow(ResultSet rs) throws SQLException {
        return new ReportEntry(rs.getString("account_id"),
                               rs.getDouble("amount"));
    }
}

class ReportEntry {

    private final String accountId;
    private final double amount;

    ReportEntry(String accountId, double amount) {
        this.accountId = accountId;
        this.amount = amount;
    }

    String getAccountId() {
        return accountId;
    }

    double getAmount() {
        return amount;
    }
}
