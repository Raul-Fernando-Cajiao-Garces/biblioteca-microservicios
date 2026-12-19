package com.practica.svc_users.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "miembros")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Miembro {

    @Id
    private String id;
    private String nombre;
    private String email;
    private String tipoMiembro;
    private String fechaRegistro;
    private Integer prestamosActivos;
}
