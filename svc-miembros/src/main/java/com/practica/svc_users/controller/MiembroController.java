package com.practica.svc_users.controller;

import com.practica.svc_users.model.Miembro;
import com.practica.svc_users.repository.MiembroRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RestController
public class MiembroController {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.ENGLISH);

    private final MiembroRepository miembroRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public MiembroController(MiembroRepository miembroRepository,
                             StringRedisTemplate redisTemplate,
                             ObjectMapper objectMapper) {
        this.miembroRepository = miembroRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/miembros/health")
    public Map<String, Object> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("service", "svc-miembros");
        status.put("port", 8093);
        return status;
    }

    @PostMapping("/miembros")
    public ResponseEntity<Miembro> crearMiembro(@RequestBody Miembro miembro) {
        if (miembro.getId() == null || miembro.getId().isBlank()) {
            long siguiente = miembroRepository.count() + 1;
            miembro.setId(String.format("M%03d", siguiente));
        }
        if (miembro.getFechaRegistro() == null || miembro.getFechaRegistro().isBlank()) {
            miembro.setFechaRegistro(LocalDate.now().format(DATE_FMT));
        }
        if (miembro.getPrestamosActivos() == null) {
            miembro.setPrestamosActivos(0);
        }

        Miembro guardado = miembroRepository.save(miembro);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    @GetMapping("/miembros/{id}")
    public ResponseEntity<Map<String, Object>> obtenerMiembro(@PathVariable String id) {
        long inicio = System.currentTimeMillis();
        String cacheKey = "miembro:" + id;

        String cachedJson = redisTemplate.opsForValue().get(cacheKey);
        if (cachedJson != null) {
            Miembro miembro = objectMapper.readValue(cachedJson, Miembro.class);
            long duracion = System.currentTimeMillis() - inicio;

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("fuente", "CACHE Redis (~2ms)");
            respuesta.put("tiempoMs", duracion);
            respuesta.put("datos", miembro);
            return ResponseEntity.ok(respuesta);
        }

        Optional<Miembro> encontrado = miembroRepository.findById(id);
        if (encontrado.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Miembro miembro = encontrado.get();
        String json = objectMapper.writeValueAsString(miembro);
        redisTemplate.opsForValue().set(cacheKey, json, Duration.ofSeconds(120));
        long duracion = System.currentTimeMillis() - inicio;

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("fuente", "BASE DE DATOS (~80ms)");
        respuesta.put("tiempoMs", duracion);
        respuesta.put("datos", miembro);
        return ResponseEntity.ok(respuesta);
    }
}
