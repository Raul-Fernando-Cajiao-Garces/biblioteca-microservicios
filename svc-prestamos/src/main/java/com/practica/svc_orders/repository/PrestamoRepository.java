package com.practica.svc_orders.repository;

import com.practica.svc_orders.model.Prestamo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrestamoRepository extends JpaRepository<Prestamo, String> {
}
