package com.kcserver.vermietung.repository;
import com.kcserver.vermietung.entity.VermietungBankverbindungen;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface VermietungBankverbindungenRepository extends JpaRepository<VermietungBankverbindungen,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from VermietungBankverbindungen b where b.id=1")
    Optional<VermietungBankverbindungen> findLocked();
}
