package com.renzozavala.billeterasegura.libro;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AsientoRepository extends JpaRepository<Asiento, UUID> {
}