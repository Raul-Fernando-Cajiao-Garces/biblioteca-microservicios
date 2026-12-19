package com.practica.svc_auth.repository;

import com.practica.svc_auth.model.Libro;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LibroRepository extends JpaRepository<Libro, String> {
}
