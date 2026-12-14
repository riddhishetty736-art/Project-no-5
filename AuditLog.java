import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * One row per audited change. This class deliberately does NOT extend AuditableEntity,
 * otherwise saving an audit record would trigger the listener again (endless loop).
 */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity_name", nullable = false, length = 100)
    private String entityName;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AuditAction action;

    @Column(name = "performed_by", nullable = false, length = 50)
    private String performedBy;

    @Column(name = "performed_at", nullable = false)
    private LocalDateTime performedAt;

    @Column(length = 500)
    private String details;

    protected AuditLog() {
        // required by JPA
    }

    public AuditLog(String entityName, Long entityId, AuditAction action,
                    String performedBy, LocalDateTime performedAt, String details) {
        this.entityName = entityName;
        this.entityId = entityId;
        this.action = action;
        this.performedBy = performedBy;
        this.performedAt = performedAt;
        this.details = details;
    }

    public Long getId() { return id; }
    public String getEntityName() { return entityName; }
    public Long getEntityId() { return entityId; }
    public AuditAction getAction() { return action; }
    public String getPerformedBy() { return performedBy; }
    public LocalDateTime getPerformedAt() { return performedAt; }
    public String getDetails() { return details; }
}
