import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

/**
 * Builds the Hibernate SessionFactory (which is also a JPA EntityManagerFactory)
 * once and hands out EntityManagers. All settings are in code, so no
 * persistence.xml file (and no extra folder) is needed.
 */
public final class JpaUtil {

    // Built the first time this class is used; this is also when Hibernate creates the tables.
    private static final SessionFactory FACTORY = buildSessionFactory();

    private JpaUtil() {
    }

    private static SessionFactory buildSessionFactory() {
        Configuration config = new Configuration();

        // H2 in-memory database. DB_CLOSE_DELAY=-1 keeps it alive while the JVM runs,
        // which matters because the audit listener opens its own connection.
        config.setProperty("jakarta.persistence.jdbc.driver", "org.h2.Driver");
        config.setProperty("jakarta.persistence.jdbc.url", "jdbc:h2:mem:auditdb;DB_CLOSE_DELAY=-1");
        config.setProperty("jakarta.persistence.jdbc.user", "sa");
        config.setProperty("jakarta.persistence.jdbc.password", "");

        // Hibernate creates the tables automatically on startup
        config.setProperty("hibernate.hbm2ddl.auto", "create");

        // Change show_sql to true if you want to see the SQL in the console
        config.setProperty("hibernate.show_sql", "false");
        config.setProperty("hibernate.format_sql", "true");

        config.addAnnotatedClass(AuditLog.class);
        config.addAnnotatedClass(Product.class);
        config.addAnnotatedClass(Customer.class);

        return config.buildSessionFactory();
    }

    public static EntityManager createEntityManager() {
        return FACTORY.createEntityManager();
    }

    public static void shutdown() {
        if (FACTORY.isOpen()) {
            FACTORY.close();
        }
    }
}
