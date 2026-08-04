import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/* =========================================================================
 * Q1. What is the exact cause of ConcurrentModificationException in Java?
 * =========================================================================
 * ArrayList maintains an internal 'modCount' field that is incremented on
 * every STRUCTURAL modification - any operation that changes the list's size
 * (add, remove, clear). When an iterator is created it copies modCount into
 * its own 'expectedModCount'. Every call to Itr.next() first calls
 * checkForComodification(), which compares the two values and throws
 * ConcurrentModificationException if they differ.
 *
 * So the exact cause is: the collection was structurally modified after the
 * iterator was created, through any route other than the iterator itself,
 * and the iterator detected the mismatch on a subsequent next() call.
 *
 * 
 * Q2. What code pattern at line 142 most likely triggered this error?
 * =========================================================================
 * A filter loop that removes from the very list it is iterating:
 *
 *     for (Transaction t : transactions) {      // hidden Iterator created
 *         if (t.isReversed()) {
 *             transactions.remove(t);           // line 142: modCount++
 *         }
 *     }                                         // next() -> CME
 *
 *
 * =========================================================================
 * Q3. Minimal code change that resolves this safely
 * =========================================================================
 *
 *     transactions.removeIf(Transaction::isReversed);
 *
 * removeIf performs the removal through the collection's own internal
 * traversal, so modCount stays consistent and no CME is possible. It also
 * fixes the skipped-element bug described above.
 *
 * Pre-Java-8 equivalent, if the code base targets Java 7 - use the
 * iterator's own remove(), the only mutation an iterator tolerates because
 * it re-syncs expectedModCount afterwards:
 *
 *     Iterator<Transaction> it = transactions.iterator();
 *     while (it.hasNext()) {
 *         if (it.next().isReversed()) {
 *             it.remove();
 *         }
 *     }
 */
class Task2Analysis {

    public List<Transaction> filterTransactions(List<Transaction> transactions) {

        // FIX: defensive - a null statement body previously NPE'd in the loop.
        if (transactions == null) {
            return new ArrayList<>();
        }

        // FIX: was a for-each over 'transactions' that called
        // transactions.remove(t) inside the loop. That structural
        // modification invalidated the iterator's expectedModCount and threw
        // ConcurrentModificationException on the following next() call.
        // removeIf mutates the list through its own internal traversal, so
        // modCount stays consistent. It also fixes the silent element-skipping
        // that the old pattern caused when two adjacent entries matched.
        transactions.removeIf(Transaction::isReversed);

        return transactions;
    }

}

class Transaction {

    private final String id;
    private final boolean reversed;

    Transaction(String id, boolean reversed) {
        this.id = id;
        this.reversed = reversed;
    }

    String getId() {
        return id;
    }

    boolean isReversed() {
        return reversed;
    }
}
