package com.restaurantqr.qr.repository;

import com.restaurantqr.qr.entity.QrCode;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Every query for owners names the restaurant. Do not use findById for restaurant data. */
public interface QrCodeRepository extends JpaRepository<QrCode, Long> {

    @Query("""
            select q from QrCode q join fetch q.table t
            where q.restaurantId = :restaurantId and q.status <> QrStatus.REPLACED
            order by t.tableNumber
            """)
    List<QrCode> findCurrent(Long restaurantId);

    @Query("select q from QrCode q where q.table.id = :tableId and q.status <> QrStatus.REPLACED")
    Optional<QrCode> findCurrentOfTable(Long tableId);

    /** Locks the code, so that pressing "Replace" twice cannot create two new codes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from QrCode q where q.id = :id and q.restaurantId = :restaurantId")
    Optional<QrCode> findForUpdate(Long id, Long restaurantId);

    /** Used for customers, who have only the token. */
    @Query("select q from QrCode q join fetch q.table where q.token = :token")
    Optional<QrCode> findByToken(String token);

    /** Orders for one code are saved one after another, so a repeated request finds the first order. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from QrCode q where q.token = :token")
    Optional<QrCode> findByTokenForUpdate(String token);

    @Modifying
    @Query("delete from QrCode q where q.table.id = :tableId")
    void deleteAllOfTable(Long tableId);
}
