import jakarta.persistence.EntityNotFoundException;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Self-checking program: performs create / update / delete operations and verifies
 * that the audit log was written correctly. Prints PASS or FAIL for every check.
 *
 * Run with:  mvn compile exec:java -Drun.class=AuditCheck
 */
public class AuditCheck {

    private static final GenericRepository<Product> products = new GenericRepository<>(Product.class);
    private static final GenericRepository<Customer> customers = new GenericRepository<>(Customer.class);
    private static final AuditLogRepository auditLogs = new AuditLogRepository();

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        try {
            createWritesCreateLog();
            preCallbacksFillAuditColumns();
            updateWritesUpdateLog();
            deleteWritesDeleteLog();
            userDefaultsToSystem();
            runAsRestoresPreviousUser();
            userContextIsPerThread();
            updatingMissingEntityFails();
        } catch (Exception ex) {
            failed++;
            System.out.println("FAIL  unexpected error: " + ex);
            ex.printStackTrace(System.out);
        } finally {
            UserContext.clear();
            JpaUtil.shutdown();
        }

        System.out.println();
        System.out.println(passed + " checks passed, " + failed + " failed.");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void createWritesCreateLog() {
        UserContext.setCurrentUser("tester");
        Product product = products.save(new Product("Keyboard", new BigDecimal("1500.00"), 5));

        List<AuditLog> logs = auditLogs.findByEntity("Product", product.getId());
        check("create: exactly one log row", logs.size() == 1);
        check("create: action is CREATE", logs.get(0).getAction() == AuditAction.CREATE);
        check("create: user is tester", "tester".equals(logs.get(0).getPerformedBy()));
        check("create: timestamp is set", logs.get(0).getPerformedAt() != null);
        check("create: details contain the product name", logs.get(0).getDetails().contains("Keyboard"));
        UserContext.clear();
    }

    private static void preCallbacksFillAuditColumns() {
        UserContext.setCurrentUser("creator");
        Product product = products.save(new Product("Mouse", new BigDecimal("500.00"), 20));
        check("pre-persist: createdBy is set", "creator".equals(product.getCreatedBy()));
        check("pre-persist: createdAt is set", product.getCreatedAt() != null);

        UserContext.setCurrentUser("editor");
        Product updated = products.update(product.getId(), p -> p.setQuantity(15));
        check("pre-update: createdBy never changes", "creator".equals(updated.getCreatedBy()));
        check("pre-update: updatedBy is the editor", "editor".equals(updated.getUpdatedBy()));
        UserContext.clear();
    }

    private static void updateWritesUpdateLog() {
        UserContext.setCurrentUser("alice");
        Product product = products.save(new Product("Monitor", new BigDecimal("9000.00"), 4));

        UserContext.setCurrentUser("bob");
        products.update(product.getId(), p -> p.setPrice(new BigDecimal("8500.00")));

        List<AuditLog> logs = auditLogs.findByEntity("Product", product.getId());
        check("update: two log rows (create + update)", logs.size() == 2);
        check("update: second action is UPDATE", logs.get(1).getAction() == AuditAction.UPDATE);
        check("update: user is bob", "bob".equals(logs.get(1).getPerformedBy()));
        check("update: details show the new price", logs.get(1).getDetails().contains("8500"));
        UserContext.clear();
    }

    private static void deleteWritesDeleteLog() {
        UserContext.setCurrentUser("alice");
        Customer customer = customers.save(new Customer("Test User", "test@example.com"));

        UserContext.setCurrentUser("admin");
        customers.delete(customer.getId());

        List<AuditLog> logs = auditLogs.findByEntity("Customer", customer.getId());
        check("delete: two log rows (create + delete)", logs.size() == 2);
        check("delete: second action is DELETE", logs.get(1).getAction() == AuditAction.DELETE);
        check("delete: user is admin", "admin".equals(logs.get(1).getPerformedBy()));
        check("delete: row is really gone", customers.findById(customer.getId()).isEmpty());
        UserContext.clear();
    }

    private static void userDefaultsToSystem() {
        UserContext.clear();
        Customer customer = customers.save(new Customer("Anonymous", "anon@example.com"));

        List<AuditLog> logs = auditLogs.findByEntity("Customer", customer.getId());
        check("default user: SYSTEM is used when none is set", "SYSTEM".equals(logs.get(0).getPerformedBy()));
    }

    private static void runAsRestoresPreviousUser() {
        UserContext.setCurrentUser("first");
        String inside = UserContext.runAs("second", UserContext::getCurrentUser);

        check("runAs: runs as the temporary user", "second".equals(inside));
        check("runAs: previous user is restored", "first".equals(UserContext.getCurrentUser()));
        UserContext.clear();
    }

    private static void userContextIsPerThread() {
        UserContext.setCurrentUser("main-user");
        AtomicReference<String> seenByOtherThread = new AtomicReference<>();

        Thread other = new Thread(() -> seenByOtherThread.set(UserContext.getCurrentUser()));
        other.start();
        try {
            other.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        check("ThreadLocal: other thread does not see main-user", "SYSTEM".equals(seenByOtherThread.get()));
        check("ThreadLocal: main thread keeps its user", "main-user".equals(UserContext.getCurrentUser()));
        UserContext.clear();
    }

    private static void updatingMissingEntityFails() {
        boolean thrown = false;
        try {
            products.update(999_999L, p -> p.setQuantity(1));
        } catch (EntityNotFoundException ex) {
            thrown = true;
        }
        check("missing entity: update throws EntityNotFoundException", thrown);
    }

    private static void check(String description, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + description);
        } else {
            failed++;
            System.out.println("FAIL  " + description);
        }
    }
}
