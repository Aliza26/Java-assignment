import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class DocumentValidator {

    private static final Logger log =
            LoggerFactory.getLogger(DocumentValidator.class);

    public ValidationResult validate(Document doc) {

        // FIX: (issues 1 and 2, root cause) the null-document and empty-content
        // cases no longer throw RuntimeException. They are expected validation
        // outcomes, so they are returned as an invalid ValidationResult and
        // logged at WARN/DEBUG with a message only - no stack trace. This is
        // what stops the log flooding, and it removes the cost of building an
        // exception on a routine path.
        if (doc == null) {
            log.warn("Validation skipped: document was null");
            return ValidationResult.invalid("Document is null");
        }

        try {
            String content = doc.extractContent();

            // FIX: added a null check on content. extractContent() may return
            // null, and content.isEmpty() would then throw NPE - which the old
            // catch-all would have swallowed and reported as 'return null',
            // hiding a real defect behind issue 2.
            if (content == null || content.isEmpty()) {
                log.debug("Validation failed for document {}: empty content",
                          doc.getId());
                return ValidationResult.invalid("Empty content");
            }

            return runValidationRules(content);

        } catch (RuntimeException e) {
            // FIX: (issue 1) e.printStackTrace() wrote to System.err, bypassing
            // the logging framework entirely - no timestamp, no level, no
            // logger name, no correlation id, and impossible to filter or ship
            // to a log aggregator. Replaced with log.error(..., e): passing the
            // throwable as the LAST argument is how SLF4J renders a stack
            // trace, and it takes no {} placeholder of its own.
            //
            // FIX: (issue 2) 'return null' pushed the failure onto every caller
            // as an invisible landmine - see issue 3 below, which is its direct
            // consequence. An invalid ValidationResult is returned instead, so
            // the return type itself carries the outcome and the method never
            // returns null.
            //
            // Note the narrowed catch: only unexpected runtime faults reach
            // here now, which is why ERROR with a full stack trace is the
            // correct severity. Real errors are no longer buried among
            // thousands of routine validation traces.
            log.error("Unexpected error validating document {}", doc.getId(), e);
            return ValidationResult.invalid("Validation error: " + e.getMessage());
        }
    }

    public void validateBatch(List<Document> docs) {

        // FIX: guard against a null batch rather than NPE in the for-each.
        if (docs == null) {
            log.warn("validateBatch called with a null document list");
            return;
        }

        for (Document doc : docs) {
            try {
                ValidationResult r = validate(doc);

                // FIX: (issue 3) 'r.isValid()' threw NullPointerException
                // whenever validate() returned null - i.e. on every document
                // that failed validation - and that NPE was then swallowed by
                // issue 4, so an entire failing document class looked like a
                // clean run. Structurally fixed by issue 2 (validate() no
                // longer returns null); the explicit null check remains as
                // cheap insurance in case any other code path regresses.
                if (r == null) {
                    log.error("validate() returned null for document {} - "
                              + "skipping", doc == null ? "null" : doc.getId());
                    continue;
                }

                if (r.isValid()) {
                    saveResult(r);
                } else {
                    // FIX: expected failures are recorded at INFO with the
                    // reason and no stack trace, so support can see WHICH
                    // documents failed and why without wading through traces.
                    log.info("Document {} failed validation: {}",
                             doc.getId(), r.getMessage());
                }

            } catch (RuntimeException e) {
                // FIX: (issue 4) the catch block was completely empty, so any
                // failure vanished with zero trace and a systematically broken
                // document type was indistinguishable from success. Now logged
                // at ERROR with the document id for context, and the loop
                // continues to the next document - swallowing to keep the batch
                // alive is a legitimate choice, swallowing SILENTLY is not.
                log.error("Failed to process document {} in batch; "
                          + "continuing with the next document",
                          doc == null ? "null" : doc.getId(), e);
            }
        }
    }

  
    private ValidationResult runValidationRules(String content) {
        return ValidationResult.valid();
    }


    private void saveResult(ValidationResult result) {
        // existing persistence logic - not modified
    }
}

class Document {

    private final String id;
    private final String content;

    Document(String id, String content) {
        this.id = id;
        this.content = content;
    }

    String getId() {
        return id;
    }

    String extractContent() {
        return content;
    }
}

class ValidationResult {

    private final boolean valid;
    private final String message;

    private ValidationResult(boolean valid, String message) {
        this.valid = valid;
        this.message = message;
    }

    static ValidationResult valid() {
        return new ValidationResult(true, "OK");
    }

    static ValidationResult invalid(String message) {
        return new ValidationResult(false, message);
    }

    boolean isValid() {
        return valid;
    }

    String getMessage() {
        return message;
    }
}
