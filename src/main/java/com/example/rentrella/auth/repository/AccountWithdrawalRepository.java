package com.example.rentrella.auth.repository;

import com.example.rentrella.umbrella.entity.LossReport;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AccountWithdrawalRepository {

    private final EntityManager entityManager;

    public void deleteAccountRecords(Long userId, String email) {
        // Delete dependent records before their referenced notifications, rentals and user.
        entityManager.createQuery("""
                delete from PushDelivery d where d.notification.id in (
                    select n.id from Notification n where n.user.id = :userId
                    or n.rental.id in (select r.id from Rental r where r.user.id = :userId)
                )
                """).setParameter("userId", userId).executeUpdate();
        entityManager.createQuery("""
                delete from Notification n where n.user.id = :userId
                or n.rental.id in (select r.id from Rental r where r.user.id = :userId)
                """).setParameter("userId", userId).executeUpdate();
        entityManager.createQuery("""
                select l from LossReport l left join fetch l.rental r left join fetch r.umbrella
                where l.reporter.id = :userId or r.user.id = :userId
                """, LossReport.class).setParameter("userId", userId).getResultList()
                .forEach(LossReport::detachAccount);
        entityManager.flush();
        entityManager.createQuery("delete from Rental r where r.user.id = :userId")
                .setParameter("userId", userId).executeUpdate();
        entityManager.createQuery("delete from RentalLog r where r.userId = :userId")
                .setParameter("userId", userId).executeUpdate();
        entityManager.createQuery("update Inquiry i set i.user = null where i.user.id = :userId")
                .setParameter("userId", userId).executeUpdate();
        entityManager.createQuery("delete from PushToken p where p.user.id = :userId")
                .setParameter("userId", userId).executeUpdate();
        entityManager.createQuery("delete from RefreshToken t where t.user.id = :userId")
                .setParameter("userId", userId).executeUpdate();
        entityManager.createQuery("delete from EmailVerificationCode c where c.email = :email")
                .setParameter("email", email).executeUpdate();
        // Bulk deletes bypass the persistence context, including rentals loaded while preserving reports.
        entityManager.clear();
    }
}
