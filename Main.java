import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Demo: three different users create, change and delete records, then the
 * audit table is printed so you can see every action was recorded automatically.
 */
public class Main {

    // Kept in a field so the logger setting is not garbage collected.
    private static final Logger HIBERNATE_LOGGER = Logger.getLogger("org.hibernate");

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        HIBERNATE_LOGGER.setLevel(Level.WARNING); // hide Hibernate start-up noise

        GenericRepository<Product> products = new GenericRepository<>(Product.class);
        GenericRepository<Customer> customers = new GenericRepository<>(Customer.class);
        AuditLogRepository auditLogs = new AuditLogRepository();

        try {
            // 1. alice creates a product and a customer
            UserContext.setCurrentUser("alice");
            Product laptop = products.save(new Product("Laptop", new BigDecimal("55000.00"), 10));
            Customer customer = customers.save(new Customer("Riya Shah", "riya@example.com"));
            System.out.println("alice created product #" + laptop.getId() + " and customer #" + customer.getId());

            // 2. bob changes the price and the stock
            UserContext.setCurrentUser("bob");
            products.update(laptop.getId(), p -> {
                p.setPrice(new BigDecimal("52999.00"));
                p.setQuantity(8);
            });
            System.out.println("bob updated product #" + laptop.getId());

            // 3. runAs() temporarily switches the user for one operation
            UserContext.runAs("dave", () ->
                    customers.update(customer.getId(), c -> c.setEmail("riya.shah@example.com")));
            System.out.println("dave updated customer #" + customer.getId());

            // 4. carol deletes the product
            UserContext.setCurrentUser("carol");
            products.delete(laptop.getId());
            System.out.println("carol deleted product #" + laptop.getId());

            // 5. an operation with no user set falls back to SYSTEM
            UserContext.clear();
            customers.save(new Customer("Batch Import", "import@example.com"));

            printAuditTrail(auditLogs.findAll());
        } finally {
            UserContext.clear();
            JpaUtil.shutdown();
        }
    }

    private static void printAuditTrail(List<AuditLog> logs) {
        System.out.println();
        System.out.println("================================ AUDIT TRAIL ================================");
        System.out.printf("%-3s | %-9s | %-9s | %-6s | %-7s | %-19s | %s%n",
                "ID", "ENTITY", "ENTITY ID", "ACTION", "USER", "TIME", "DETAILS");
        System.out.println("-----------------------------------------------------------------------------");
        for (AuditLog log : logs) {
            System.out.printf("%-3d | %-9s | %-9d | %-6s | %-7s | %-19s | %s%n",
                    log.getId(),
                    log.getEntityName(),
                    log.getEntityId(),
                    log.getAction(),
                    log.getPerformedBy(),
                    log.getPerformedAt().format(TIME_FORMAT),
                    log.getDetails());
        }
        System.out.println("=============================================================================");
        System.out.println(logs.size() + " audit records written.");
    }
}
