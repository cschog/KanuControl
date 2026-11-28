package com.kcserver.vermietung.repository;
import com.kcserver.vermietung.entity.Mietverhaeltnis;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface MietverhaeltnisRepository extends JpaRepository<Mietverhaeltnis,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Mietverhaeltnis m where m.id=:id") Optional<Mietverhaeltnis> findLockedById(@Param("id") Long id);
    List<Mietverhaeltnis> findByStatus(String status);
}
