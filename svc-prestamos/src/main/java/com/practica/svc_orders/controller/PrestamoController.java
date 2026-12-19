package com.practica.svc_orders.controller;

import com.practica.svc_orders.model.Prestamo;
import com.practica.svc_orders.repository.PrestamoRepository;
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
public class PrestamoController {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.ENGLISH);

    private final PrestamoRepository prestamoRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public PrestamoController(PrestamoRepository prestamoRepository,
                              StringRedisTemplate redisTemplate,
                              ObjectMapper objectMapper) {
        this.prestamoRepository = prestamoRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/prestamos/health")
    public Map<String, Object> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("service", "svc-prestamos");
        status.put("port", 8092);
        return status;
    }

    @PostMapping("/prestamos")
    public ResponseEntity<Prestamo> crearPrestamo(@RequestBody Prestamo prestamo) {
        LocalDate hoy = LocalDate.now();
        if (prestamo.getId() == null || prestamo.getId().isBlank()) {
            prestamo.setId("PRE-" + System.currentTimeMillis());
        }
        if (prestamo.getFechaPrestamo() == null || prestamo.getFechaPrestamo().isBlank()) {
            prestamo.setFechaPrestamo(hoy.format(DATE_FMT));
        }
        if (prestamo.getFechaDevolucionEstimada() == null || prestamo.getFechaDevolucionEstimada().isBlank()) {
            prestamo.setFechaDevolucionEstimada(hoy.plusDays(14).format(DATE_FMT));
        }
        prestamo.setFechaDevolucionReal(null);
        if (prestamo.getEstado() == null || prestamo.getEstado().isBlank()) {
            prestamo.setEstado("ACTIVO");
        }

        Prestamo guardado = prestamoRepository.save(prestamo);
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    @GetMapping("/prestamos/{id}")
    public ResponseEntity<Map<String, Object>> obtenerPrestamo(@PathVariable String id) {
        long inicio = System.currentTimeMillis();
        String cacheKey = "prestamo:" + id;

        String cachedJson = redisTemplate.opsForValue().get(cacheKey);
        if (cachedJson != null) {
            Prestamo prestamo = objectMapper.readValue(cachedJson, Prestamo.class);
            long duracion = System.currentTimeMillis() - inicio;

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("fuente", "CACHE Redis (~2ms)");
            respuesta.put("tiempoMs", duracion);
            respuesta.put("datos", prestamo);
            return ResponseEntity.ok(respuesta);
        }

        Optional<Prestamo> encontrado = prestamoRepository.findById(id);
        if (encontrado.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Prestamo prestamo = encontrado.get();
        String json = objectMapper.writeValueAsString(prestamo);
        redisTemplate.opsForValue().set(cacheKey, json, Duration.ofSeconds(60));
        long duracion = System.currentTimeMillis() - inicio;

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("fuente", "BASE DE DATOS (~80ms)");
        respuesta.put("tiempoMs", duracion);
        respuesta.put("datos", prestamo);
        return ResponseEntity.ok(respuesta);
    }

    @PutMapping("/prestamos/{id}/devolver")
    public ResponseEntity<Prestamo> devolverPrestamo(@PathVariable String id) {
        Optional<Prestamo> encontrado = prestamoRepository.findById(id);
        if (encontrado.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Prestamo prestamo = encontrado.get();
        prestamo.setFechaDevolucionReal(LocalDate.now().format(DATE_FMT));
        prestamo.setEstado("DEVUELTO");

        Prestamo actualizado = prestamoRepository.save(prestamo);
        redisTemplate.delete("prestamo:" + id);
        return ResponseEntity.ok(actualizado);
    }
}
