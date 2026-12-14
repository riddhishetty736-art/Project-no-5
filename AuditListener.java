import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;

import java.time.LocalDateTime;
import java.util.logging.Logger;

/**
 * JPA entity listener that records who changed what and when.
 *
 * It works in two stages:
 *  - The "Pre" callbacks run before the SQL statement. They stamp the entity itself
 *    (createdBy, updatedBy, ...), which is why they can still change the entity.
 *  - The "Post" callbacks run after the SQL statement. At that point the generated ID
 *    is available, so this is where the AuditLog row is written.
 */
public class AuditListener {

    private static final Logger LOG = Logger.getLogger(AuditListener.class.getName());

    // ---------- Pre callbacks: capture who/when on the entity ----------

    @PrePersist
    public void beforeCreate(AuditableEntity entity) {
        String user = UserContext.getCurrentUser();
        LocalDateTime now = LocalDateTime.now();

        entity.setCreatedBy(user);
        entity.setCreatedAt(now);
        entity.setUpdatedBy(user);
        entity.setUpdatedAt(now);
    }

    @PreUpdate
    public void beforeUpdate(AuditableEntity entity) {
        entity.setUpdatedBy(UserContext.getCurrentUser());
        entity.setUpdatedAt(LocalDateTime.now());
    }

    @PreRemove
    public void beforeDelete(AuditableEntity entity) {
        LOG.fine(() -> UserContext.getCurrentUser() + " is deleting "
                + entity.getClass().getSimpleName() + " #" + entity.getId());
    }

    // ---------- Post callbacks: write the audit record ----------

    @PostPersist
    public void afterCreate(AuditableEntity entity) {
        writeAuditLog(entity, AuditAction.CREATE);
    }

    @PostUpdate
    public void afterUpdate(AuditableEntity entity) {
        writeAuditLog(entity, AuditAction.UPDATE);
    }

    @PostRemove
    public void afterDelete(AuditableEntity entity) {
        writeAuditLog(entity, AuditAction.DELETE);
    }

    /**
     * The JPA specification says a callback should not use the EntityManager that is
     * currently flushing. To stay safe, the audit row is saved with its own
     * EntityManager and its own short transaction.
     *
     * Trade-off: the audit row is committed even if the business transaction rolls
     * back later. For a college project this is fine and it is documented in the README.
     */
    private void writeAuditLog(AuditableEntity entity, AuditAction action) {
        AuditLog log = new AuditLog(
                entity.getClass().getSimpleName(),
                entity.getId(),
                action,
                UserContext.getCurrentUser(),
                LocalDateTime.now(),
                entity.auditSummary());

        EntityManager em = JpaUtil.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(log);
            tx.commit();
        } catch (RuntimeException ex) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }
}
