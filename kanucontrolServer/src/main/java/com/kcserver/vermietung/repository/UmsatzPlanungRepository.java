package com.kcserver.vermietung.repository;
import com.kcserver.vermietung.entity.UmsatzPlanung;
import org.springframework.data.jpa.repository.JpaRepository;
public interface UmsatzPlanungRepository extends JpaRepository<UmsatzPlanung,Long> { java.util.Optional<UmsatzPlanung> findByBuchungIdAndJahr(Long buchungId,int jahr); }
