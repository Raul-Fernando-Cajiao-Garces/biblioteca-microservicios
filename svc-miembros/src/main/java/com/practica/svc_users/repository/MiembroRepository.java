package com.practica.svc_users.repository;

import com.practica.svc_users.model.Miembro;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MiembroRepository extends JpaRepository<Miembro, String> {
}
