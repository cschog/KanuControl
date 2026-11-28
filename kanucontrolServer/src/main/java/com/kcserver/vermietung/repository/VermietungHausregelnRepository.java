package com.kcserver.vermietung.repository;
import com.kcserver.vermietung.entity.VermietungHausregeln;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface VermietungHausregelnRepository extends JpaRepository<VermietungHausregeln,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from VermietungHausregeln h where h.id=1")
    Optional<VermietungHausregeln> findLocked();
}
