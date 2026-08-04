import java.util.ArrayList;
import java.util.Date;
import java.util.List;


class LoanAccountService {

    private static final double BALANCE_EPSILON = 0.001d;

    public List<LoanAccount> getOverdueLoans(List<LoanAccount> accounts) {

        // FIX: result was initialised to null, so result.add() threw NPE. Now initialise to empty list.
        List<LoanAccount> result = new ArrayList<>();

        // FIX: checked NPE on null accounts, just return empty list
        if (accounts == null) {
            return result;
        }

        // FIX: grab "now" once so the whole batch is judged against the same instant
        final Date now = new Date();

        for (LoanAccount account : accounts) {

            final Date dueDate = account.getDueDate();

            // FIX: checked NPE on null dueDate, just skip those accounts
            if (dueDate == null) {
                continue;
            }

            if (dueDate.before(now)) {
                // FIX: was "> 0", but it can leave a tiny double residue
                // instead of an exact 0.0, so given it a small epsilon to avoid false positives
                if (account.getOutstandingBalance() > BALANCE_EPSILON) {
                    result.add(account);
                }
            }
        }

        return result;
    }
}


class LoanAccount {

    private final String accountId;
    private final Date dueDate;
    private final double outstandingBalance;

    LoanAccount(String accountId, Date dueDate, double outstandingBalance) {
        this.accountId = accountId;
        this.dueDate = dueDate;
        this.outstandingBalance = outstandingBalance;
    }

    String getAccountId() {
        return accountId;
    }

    Date getDueDate() {
        return dueDate;
    }

    double getOutstandingBalance() {
        return outstandingBalance;
    }
}
