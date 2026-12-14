import jakarta.persistence.EntityManager;

import java.util.List;

/** Read-only access to the audit trail. */
public class AuditLogRepository {

    public List<AuditLog> findAll() {
        EntityManager em = JpaUtil.createEntityManager();
        try {
            return em.createQuery("SELECT a FROM AuditLog a ORDER BY a.id", AuditLog.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<AuditLog> findByEntity(String entityName, Long entityId) {
        EntityManager em = JpaUtil.createEntityManager();
        try {
            return em.createQuery(
                            "SELECT a FROM AuditLog a "
                                    + "WHERE a.entityName = :name AND a.entityId = :id "
                                    + "ORDER BY a.id", AuditLog.class)
                    .setParameter("name", entityName)
                    .setParameter("id", entityId)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
