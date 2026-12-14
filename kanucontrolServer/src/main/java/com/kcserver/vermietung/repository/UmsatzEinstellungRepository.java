package com.kcserver.vermietung.repository;
import com.kcserver.vermietung.entity.UmsatzEinstellung;
import org.springframework.data.jpa.repository.JpaRepository;
public interface UmsatzEinstellungRepository extends JpaRepository<UmsatzEinstellung,Integer> { @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select e from UmsatzEinstellung e where e.id=1")
 UmsatzEinstellung lock(); }
