import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


class Task1Test {

    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000;

    private final LoanAccountService service = new LoanAccountService();

    private static Date daysAgo(int days) {
        return new Date(System.currentTimeMillis() - (days * ONE_DAY_MS));
    }

    private static Date daysAhead(int days) {
        return new Date(System.currentTimeMillis() + (days * ONE_DAY_MS));
    }

    /* --- Defect 1: result initialised to null ---------------------------- */

    @Test
    @DisplayName("D1: an overdue account is returned instead of throwing NPE")
    void returnsOverdueAccountWithoutNullPointerException() {
        LoanAccount overdue = new LoanAccount("A1", daysAgo(30), 5000.00);

        List<LoanAccount> result =
                service.getOverdueLoans(Collections.singletonList(overdue));

        // Against the original code this line was never reached - result.add()
        // threw NullPointerException because result was null.
        assertEquals(1, result.size());
        assertEquals("A1", result.get(0).getAccountId());
    }

    @Test
    @DisplayName("D1: returns an empty list, never null, when nothing matches")
    void returnsEmptyListRatherThanNullWhenNoMatches() {
        LoanAccount notYetDue = new LoanAccount("A2", daysAhead(30), 5000.00);

        List<LoanAccount> result =
                service.getOverdueLoans(Collections.singletonList(notYetDue));

        assertNotNull(result, "must return an empty list, not null");
        assertTrue(result.isEmpty());
    }

    /* --- Defect 2: null dueDate on restructured accounts ---------------- */

    @Test
    @DisplayName("D2: a restructured account with a null dueDate does not NPE")
    void restructuredAccountWithNullDueDateIsSkipped() {
        LoanAccount restructured =
                new LoanAccount("RESTRUCTURED-1", null, 9000.00);

        // Against the original code this threw NullPointerException at
        // account.getDueDate().before(...) - the production failure.
        List<LoanAccount> result =
                service.getOverdueLoans(Collections.singletonList(restructured));

        assertNotNull(result);
        assertTrue(result.isEmpty(),
                "a restructured account has no due date and cannot be overdue");
    }

    @Test
    @DisplayName("D2: one null dueDate does not abort the whole batch")
    void nullDueDateDoesNotPreventLaterAccountsFromBeingProcessed() {
        List<LoanAccount> accounts = Arrays.asList(
                new LoanAccount("RESTRUCTURED-1", null, 9000.00),
                new LoanAccount("A1", daysAgo(30), 5000.00));

        List<LoanAccount> result = service.getOverdueLoans(accounts);

        assertEquals(1, result.size());
        assertEquals("A1", result.get(0).getAccountId(),
                "the account after the null dueDate must still be evaluated");
    }

    /* --- Defect 3: double compared with > 0 ----------------------------- */

    @Test
    @DisplayName("D3: a settled account with float residual is not overdue")
    void settledAccountWithFloatingPointResidualIsNotOverdue() {
        // A fully repaid loan very often holds a tiny residual rather than an
        // exact 0.0, because a double cannot represent decimal money exactly.
        // '> 0' wrongly treated this as an outstanding balance.
        LoanAccount settled = new LoanAccount("SETTLED-1", daysAgo(30), 1.0E-10);

        List<LoanAccount> result =
                service.getOverdueLoans(Collections.singletonList(settled));

        assertTrue(result.isEmpty(),
                "a settled account must not appear in the overdue report");
    }

    @Test
    @DisplayName("D3: residual from repeated double arithmetic is not overdue")
    void residualFromDoubleArithmeticIsNotOverdue() {
        // 0.1 + 0.2 - 0.3 evaluates to 5.55E-17 rather than 0.0.
        double residual = 0.1 + 0.2 - 0.3;
        LoanAccount settled =
                new LoanAccount("SETTLED-2", daysAgo(30), residual);

        assertTrue(service.getOverdueLoans(
                Collections.singletonList(settled)).isEmpty());
    }

    @Test
    @DisplayName("D3: a real outstanding balance is still reported")
    void genuineOutstandingBalanceIsStillReported() {
        // Guards against over-correcting the tolerance.
        LoanAccount overdue = new LoanAccount("A3", daysAgo(1), 0.05);

        assertEquals(1, service.getOverdueLoans(
                Collections.singletonList(overdue)).size());
    }

}