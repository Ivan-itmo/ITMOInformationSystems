package ru.itmo.routes.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@ApplicationScoped
public class ImportHistoryService {
    @PersistenceContext(unitName = "routesPU") EntityManager em;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public long start(String user) {
        Number id = (Number) em.createNativeQuery("insert into {h-schema}import_operation(username, status) values (:user, 'RUNNING') returning id")
                .setParameter("user", user).getSingleResult();
        return id.longValue();
    }
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void fail(long id, String error) {
        em.createNativeQuery("update {h-schema}import_operation set status='FAILED', error_message=:error where id=:id")
                .setParameter("error", error == null ? "Ошибка импорта" : error.substring(0, Math.min(error.length(), 1000)))
                .setParameter("id", id).executeUpdate();
    }
    @Transactional
    public List<Map<String, Object>> list(String user, boolean admin) {
        var q = em.createNativeQuery("select id, status, username, added_count, started_at, error_message from {h-schema}import_operation "
                + (admin ? "" : "where username = :user ") + "order by id desc");
        if (!admin) q.setParameter("user", user);
        @SuppressWarnings("unchecked") List<Object[]> rows = q.getResultList();
        return rows.stream().map(row -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", row[0]); item.put("status", row[1]); item.put("user", row[2]);
            item.put("addedCount", row[3]); item.put("startedAt", row[4].toString()); item.put("error", row[5]);
            return item;
        }).toList();
    }
}
