package com.datn.pc_store.modules.warranty.repository;

import com.datn.pc_store.modules.warranty.entity.WarrantyPartSerial;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WarrantyPartSerialRepository extends JpaRepository<WarrantyPartSerial, Long> {
    List<WarrantyPartSerial> findByWarrantyPartId(Long warrantyPartId);
    List<WarrantyPartSerial> findByWarrantyPartIdIn(Collection<Long> warrantyPartIds);
    Optional<WarrantyPartSerial> findByWarrantyPartIdAndProductSerialId(Long warrantyPartId, Long productSerialId);
    void deleteByWarrantyPartId(Long warrantyPartId);
    void deleteByWarrantyPartIdAndProductSerialId(Long warrantyPartId, Long productSerialId);
    void deleteByWarrantyPartIdIn(Collection<Long> warrantyPartIds);

    @Query("""
        select wps from WarrantyPartSerial wps
        join ProductSerial ps on ps.id = wps.productSerialId
        join WarrantyPart wp on wp.id = wps.warrantyPartId
        join WarrantyRequest wr on wr.id = wp.warrantyRequestId
        where lower(ps.serialNumber) = lower(:serialNumber)
          and wp.status = :partStatus
        order by ps.isTerminated asc, wr.completedAt desc, wps.id desc
        """)
    List<WarrantyPartSerial> findByReplacementSerialNumber(
            @Param("serialNumber") String serialNumber,
            @Param("partStatus") WarrantyPartStatus partStatus
    );
}
