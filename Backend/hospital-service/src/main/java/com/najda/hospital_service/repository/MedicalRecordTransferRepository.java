package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.MedicalRecordTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Accès aux données des transmissions de dossiers médicaux.
 */
@Repository
public interface MedicalRecordTransferRepository extends JpaRepository<MedicalRecordTransfer, Long> {
}
