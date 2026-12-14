import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Plain CRUD repository that works for any entity. Notice that there is no audit
 * code here at all: auditing happens in the entity listener.
 */
public class GenericRepository<T extends AuditableEntity> {

    private final Class<T> type;

    public GenericRepository(Class<T> type) {
        this.type = type;
    }

    public T save(T entity) {
        return inTransaction(em -> {
            em.persist(entity);
            return entity;
        });
    }

    /** Loads the entity, lets the caller change it, and commits (Hibernate detects the change). */
    public T update(Long id, Consumer<T> changes) {
        return inTransaction(em -> {
            T entity = findOrThrow(em, id);
            changes.accept(entity);
            return entity;
        });
    }

    public void delete(Long id) {
        inTransaction(em -> {
            em.remove(findOrThrow(em, id));
            return null;
        });
    }

    public Optional<T> findById(Long id) {
        return read(em -> Optional.ofNullable(em.find(type, id)));
    }

    public List<T> findAll() {
        return read(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<T> query = cb.createQuery(type);
            Root<T> root = query.from(type);
            query.select(root).orderBy(cb.asc(root.get("id")));
            return em.createQuery(query).getResultList();
        });
    }

    private T findOrThrow(EntityManager em, Long id) {
        T entity = em.find(type, id);
        if (entity == null) {
            throw new EntityNotFoundException(type.getSimpleName() + " with id " + id + " was not found.");
        }
        return entity;
    }

    private <R> R inTransaction(Function<EntityManager, R> work) {
        EntityManager em = JpaUtil.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            R result = work.apply(em);
            tx.commit();
            return result;
        } catch (RuntimeException ex) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    private <R> R read(Function<EntityManager, R> work) {
        EntityManager em = JpaUtil.createEntityManager();
        try {
            return work.apply(em);
        } finally {
            em.close();
        }
    }
}
