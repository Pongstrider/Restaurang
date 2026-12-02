package se.storgatan.schema.startup;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import se.storgatan.schema.auth.PasswordUtil;
import se.storgatan.schema.entity.Employee;

@Singleton
@Startup
public class DataSeeder {

    private static final String DEFAULT_PASSWORD = "storgatan123";

    private static final String[][] EMPLOYEES = {
            {"Erik", "erik@storgatan.se"},
            {"Sara", "sara@storgatan.se"},
            {"Lina", "lina@storgatan.se"},
            {"Omar", "omar@storgatan.se"},
            {"Maja", "maja@storgatan.se"},
            {"Johan", "johan@storgatan.se"},
            {"Elin", "elin@storgatan.se"},
            {"Anders", "anders@storgatan.se"},
    };

    @PersistenceContext(unitName = "default")
    private EntityManager em;

    @PostConstruct
    @Transactional
    public void init() {
        Long count = em.createQuery("SELECT COUNT(e) FROM Employee e", Long.class).getSingleResult();
        if (count > 0) return;

        String hash = PasswordUtil.hash(DEFAULT_PASSWORD);
        for (String[] emp : EMPLOYEES) {
            Employee e = new Employee();
            e.setName(emp[0]);
            e.setEmail(emp[1]);
            e.setPasswordHash(hash);
            e.setAdmin(emp[0].equals("Anders"));
            em.persist(e);
        }
    }
}
